# Lumora full self-test

- **Run:** 20261225_142554, started 2026-12-25 14:25:54
- **State:** Finished, 472 of 472 cases done, 0 left, 11m 28s of testing
- **App:** 1.23.16 (58, debug build)
- **Phone:** Google sdk_gphone64_x86_64, Android Android 17 (API 37), screen 1080 x 2400 px, 420 dpi
- **Phone at start:** battery 100% charging, battery 25.0 C, heat none, phone memory free 5757 MB of 8324 MB, app heap 9 MB, at 14:25:54
- **Build:** Debug build: Android runs it without full compilation, so merges, edits and saving take several times longer than in the APK without "debug" in its name. Read every speed result here as too slow.
- **Phone now:** battery 100% charging, battery 25.0 C, heat none, phone memory free 6039 MB of 8324 MB, app heap 88 MB, at 14:37:25
- **Time:** 11m 28s of testing, 2026-12-25 14:25:54 to 2026-12-25 14:37:25 (11m 30s on the clock)
- **Results:** 376 pass, 15 warning, 13 fail, 0 error, 68 skipped

## Score card

**Photo** 4.4/10 · **Video** 10.0/10 · **Editor** 9.8/10 · **Presets and looks** 10.0/10 · **Speed** 9.3/10 · **UX and usability** 8.5/10

## Slowest 10 cases

| Case | Title | Status | Time |
|---|---|---|---|
| CAM-MODE-01 | Auto mode takes a photo | Fail | 91532 ms |
| CAM-MODE-06 | Beauty mode takes a photo | Fail | 81120 ms |
| ENG-05 | Slider preview speed | Fail | 34246 ms |
| ENG-04 | Memory stays steady | Pass | 33998 ms |
| CAM-MODE-02 | Photo mode takes a photo | Fail | 24022 ms |
| CAM-MODE-03 | Pro mode takes a photo | Fail | 21389 ms |
| CAM-FRONT-01 | Front camera takes a selfie | Fail | 18846 ms |
| ROB-INT-02 | Camera taken away while a photo is saving | Pass | 11245 ms |
| ROB-INT-03 | Camera taken away while a video records | Fail | 10101 ms |
| ROB-INT-01 | Camera taken away while the viewfinder runs | Pass | 9129 ms |

## Camera speed by mode

| Case | Mode | Zoom | Tap to capture | Tap to saved | Save |
|---|---|---|---|---|---|
| CAM-MODE-01 | Auto | 1x | 25738 ms | 85544 ms | 2519 ms |
| CAM-MODE-02 | Photo | 1x | 7711 ms | 20817 ms | 575 ms |
| CAM-MODE-03 | Pro | 1x | 7300 ms | 19527 ms | 386 ms |
| CAM-MODE-06 | Beauty | 1x | 28846 ms | 77753 ms | 4667 ms |
| CAM-MODE-07 | RAW HDR | 1x |  | 3494 ms | 4667 ms |
| CAM-ZOOM-02 | Photo | 1x | 1949 ms | 2710 ms |  |
| CAM-FRONT-01 | Photo |  | 13670 ms | 15977 ms |  |
| CAM-VID-01 | Video |  | 665 ms | 0 ms |  |
| CAM-VID-02 | Pro video |  | 3 ms | 1215 ms |  |

## Summary by area

| Area | Cases | Done | Pass | Warn | Fail | Error | Skip | Time |
|---|---|---|---|---|---|---|---|---|
| Camera modes and zoom | 32 | 32 | 12 | 1 | 7 | 0 | 12 | 4m 37s |
| Presets | 105 | 105 | 105 | 0 | 0 | 0 | 0 | 1m 5s |
| Looks | 19 | 19 | 18 | 1 | 0 | 0 | 0 | 41s |
| Editor sliders | 97 | 97 | 96 | 1 | 0 | 0 | 0 | 1m 54s |
| Editor tools | 41 | 41 | 41 | 0 | 0 | 0 | 0 | 17s |
| Portrait tools | 31 | 31 | 29 | 0 | 2 | 0 | 0 | 12s |
| AI tools | 7 | 7 | 3 | 0 | 0 | 0 | 4 | 4s |
| Saving and export | 5 | 5 | 3 | 2 | 0 | 0 | 0 | 8s |
| Engine and speed | 19 | 19 | 17 | 1 | 1 | 0 | 0 | 1m 18s |
| User experience | 40 | 40 | 34 | 6 | 0 | 0 | 0 | 34s |
| Usability | 10 | 10 | 5 | 3 | 2 | 0 | 0 | 0s |
| Restarts, interrupts and storage | 14 | 14 | 13 | 0 | 1 | 0 | 0 | 30s |
| Each preset on the camera | 52 | 52 | 0 | 0 | 0 | 0 | 52 | 0s |

## Problems (28)

- **CAM-MODE-01** Fail, P1 major: Auto mode takes a photo. Took 85544 ms to save (aim under 2500 ms)
- **CAM-MODE-02** Fail, P1 major: Photo mode takes a photo. Took 20817 ms to save (aim under 1500 ms)
- **CAM-MODE-03** Fail, P1 major: Pro mode takes a photo. Took 19527 ms to save (aim under 1500 ms)
- **CAM-MODE-06** Fail, P1 major: Beauty mode takes a photo. Took 77753 ms to save (aim under 3000 ms)
- **CAM-MODE-07** Fail, P1 major: RAW HDR mode takes a photo. No photo: The RAW burst could not be captured
- **CAM-FRONT-01** Fail, P1 major: Front camera takes a selfie. Took 15977 ms to save (aim under 1500 ms)
- **USE-03** Fail, P1 major: Shutter to saved photo is quick. 11764 ms is over the 3000 ms limit
- **ROB-INT-03** Fail, P1 major: Camera taken away while a video records. What was in progress was lost and the app said nothing
- **PRO-LIVE-08** Fail, P2 minor: Pro: Manual focus to 50 cm shows at once. Not shown after 5 s (turned 1 ms after the first stop)
- **POR-03** Fail, P2 minor: Acne (Auto). The face hardly changed (RMSE 0.00 where it worked)
- **POR-04** Fail, P2 minor: Acne (Manual). The painted area hardly changed (RMSE 0.00)
- **ENG-05** Fail, P2 minor: Slider preview speed. 524 ms is over the 400 ms limit
- **USE-07** Fail, P2 minor: Editor sliders feel live. 524 ms is over the 400 ms limit
- **CAM-ZOOM-02** Warning, P2 minor: Photo at 1x. Took 2710 ms to save (aim under 1500 ms)
- **LOOK-15** Warning, P2 minor: Look Mono red filter. coffee: Brightness jumps by 51 levels
- **DEV-MIX-07** Warning, P2 minor: Combined edit: Strong (stress). chart: Brightness jumps by 45 levels
- **EXP-03** Warning, P2 minor: Save as PNG. Saving took 2361 ms (aim under 1500 ms)
- **EXP-04** Warning, P2 minor: Save as WEBP lossless. Saving took 3298 ms (aim under 1500 ms)
- **ENG-02** Warning, P2 minor: Full-size develop speed. 3381 ms; aim under 2500 ms
- **UX-CAM-OVERLAP** Warning, P2 minor: Camera controls do not overlap. "Preset Daily. Show presets" overlaps "Preset strength 100%"
- **UX-SET-TAP** Warning, P2 minor: Settings tap targets are big enough. "Search settings" is 277 x 18 dp
- **UX-EDI-TAP** Warning, P2 minor: Editor tap targets are big enough. "Save" is 77 x 44 dp
- **UX-EDI-CONTRAST** Warning, P2 minor: Editor text has enough contrast. "Save" has contrast 3.6:1
- **UX-GAL-OVERLAP** Warning, P2 minor: Gallery controls do not overlap. "Lumora" overlaps "Self-test 439 of 472 · UX-GAL-OVERLAP"
- **UX-SEL-TAP** Warning, P2 minor: Self-test tap targets are big enough. "All" is 44 x 48 dp
- **USE-02** Warning, P2 minor: Main actions are one tap from the camera. Not found on the camera screen: settings
- **USE-09** Warning, P3 cosmetic: Few steps from shot to edit. Takes 3 taps; 2 is the aim
- **USE-10** Warning, P3 cosmetic: Buttons follow one style. UX-CAM-OVERLAP: 1 pairs of overlapping tap targets

## All cases

### Camera modes and zoom

#### CAM-MODE-01: Auto mode takes a photo

- **Status:** Fail, 91532 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Auto; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Auto 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Auto photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Auto at 1x: 1.2 MP photo, saved in 85544 ms, brightness 90, 0.0% clipped
- **Timings:** bind 541 ms; zoom apply 1 ms; shutter to frames 25738 ms; shutter to saved 85544 ms; merge 39678 ms; save 2519 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 90.49; contrast std 58.95; saturation 0.423; clip high pct 0; clip low pct 0; sharpness 4.67; shutter to saved ms 85544; silent 0; memory java mb 39.58; memory java change mb 29.43; memory native mb 65.12; memory native change mb 42.85; screen frames 4146; screen dropped frames 1248; screen longest frame ms 1217
- **Problem:** Took 85544 ms to save (aim under 2500 ms)
- **Remark:** Saved as JPEG
- **Remark:** SMART 4 frames
- **Remark:** Noise 59.0
- **Remark:** Stage, [Stack] SMART steps: load 28070 ms, add 7616 ms, waited 20862 ms, finish 6296 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 39678 ms, encode and save 2519 ms, peak heap 92 MB of 576 MB, native 65 MB
- **Remark:** Stage, [CaptureFinisher] Finished 960x1280: noise=0.0 detail=0.00 skin=none chroma=0.3 faces=0 threads=1 in 3501 ms
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 25738 ms, finished in 59654 ms (merge 39678 ms, save 2519 ms, look 17086 ms)
- **Pictures:** images/CAM-MODE-01_auto_1.0x.jpg (768 x 1024 px, 98 KB), images/CAM-MODE-01_auto_1.0x_100pct_centre.jpg (960 x 1024 px, 204 KB), images/CAM-MODE-01_auto_1.0x_100pct_corner.jpg (960 x 1024 px, 203 KB)
- **Full-size files:** CAM-MODE-01_auto_1.0x.jpg (960 x 1280 px, 244 KB, JPG)

#### CAM-MODE-02: Photo mode takes a photo

- **Status:** Fail, 24022 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:27:26
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Photo; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Photo 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Photo photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Photo at 1x: 1.2 MP photo, saved in 20817 ms, brightness 101, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 0 ms; shutter to frames 7711 ms; shutter to saved 20817 ms; merge 12097 ms; save 575 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.65; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.05; shutter to saved ms 20817; silent 0; memory java mb 24.05; memory java change mb -15.56; memory native mb 63.99; memory native change mb -1.12; screen frames 1005; screen dropped frames 406; screen longest frame ms 1167
- **Problem:** Took 20817 ms to save (aim under 1500 ms)
- **Remark:** Saved as JPEG
- **Remark:** SMART 4 frames
- **Remark:** Noise 47.7
- **Remark:** Stage, [Stack] SMART steps: load 9183 ms, add 2526 ms, waited 7055 ms, finish 1831 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 12097 ms, encode and save 575 ms, peak heap 89 MB of 576 MB, native 78 MB
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 7711 ms, finished in 12835 ms (merge 12097 ms, save 575 ms)
- **Pictures:** images/CAM-MODE-02_photo_1.0x.jpg (768 x 1024 px, 88 KB), images/CAM-MODE-02_photo_1.0x_100pct_centre.jpg (960 x 1024 px, 189 KB), images/CAM-MODE-02_photo_1.0x_100pct_corner.jpg (960 x 1024 px, 187 KB)
- **Full-size files:** CAM-MODE-02_photo_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### CAM-MODE-03: Pro mode takes a photo

- **Status:** Fail, 21389 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:27:50
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Pro; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Pro 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Pro photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Pro at 1x: 1.2 MP photo, saved in 19527 ms, brightness 101, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 0 ms; shutter to frames 7300 ms; shutter to saved 19527 ms; merge 11470 ms; save 386 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.60; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.03; shutter to saved ms 19527; silent 0; memory java mb 75.56; memory java change mb 51.47; memory native mb 64.85; memory native change mb 0.853; screen frames 900; screen dropped frames 367; screen longest frame ms 333
- **Problem:** Took 19527 ms to save (aim under 1500 ms)
- **Remark:** Saved as JPEG
- **Remark:** SMART 4 frames
- **Remark:** Noise 47.6
- **Remark:** Stage, [Stack] SMART steps: load 9039 ms, add 1931 ms, waited 7332 ms, finish 1549 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 11470 ms, encode and save 386 ms, peak heap 79 MB of 576 MB, native 66 MB
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 7300 ms, finished in 12028 ms (merge 11470 ms, save 386 ms)
- **Pictures:** images/CAM-MODE-03_pro_1.0x.jpg (768 x 1024 px, 87 KB), images/CAM-MODE-03_pro_1.0x_100pct_centre.jpg (960 x 1024 px, 189 KB), images/CAM-MODE-03_pro_1.0x_100pct_corner.jpg (960 x 1024 px, 187 KB)
- **Full-size files:** CAM-MODE-03_pro_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### CAM-MODE-04: Night mode takes a photo

- **Status:** Skipped, 1 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:28:12
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Night; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Night 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Night photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Night isn't offered on this phone
- **Measured:** memory java mb 75.62; memory java change mb 0; memory native mb 64.85; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The phone lacks what Night needs

#### CAM-MODE-05: Portrait mode takes a photo

- **Status:** Skipped, 3 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:28:12
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Portrait; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Portrait 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Portrait photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Portrait isn't offered on this phone
- **Measured:** memory java mb 75.62; memory java change mb 0; memory native mb 64.86; memory native change mb 0.003; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The phone lacks what Portrait needs

#### CAM-MODE-06: Beauty mode takes a photo

- **Status:** Fail, 81120 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:28:12
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Beauty; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Beauty 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Beauty photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Beauty at 1x: 1.2 MP photo, saved in 77753 ms, brightness 101, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 0 ms; shutter to frames 28846 ms; shutter to saved 77753 ms; merge 28314 ms; save 4667 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.61; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.07; shutter to saved ms 77753; silent 0; memory java mb 40.75; memory java change mb -34.91; memory native mb 280; memory native change mb 215; screen frames 3344; screen dropped frames 1492; screen longest frame ms 1417
- **Problem:** Took 77753 ms to save (aim under 3000 ms)
- **Remark:** Saved as JPEG
- **Remark:** No face found: saved without retouch; SMART 4 frames
- **Remark:** Noise 47.6
- **Remark:** Stage, [Stack] SMART steps: load 20126 ms, add 4484 ms, waited 15834 ms, finish 4904 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 28314 ms, encode and save 4667 ms, peak heap 89 MB of 576 MB, native 86 MB
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 28845 ms, finished in 48591 ms (merge 28314 ms, save 4667 ms, look 15491 ms)
- **Pictures:** images/CAM-MODE-06_beauty_1.0x.jpg (768 x 1024 px, 88 KB), images/CAM-MODE-06_beauty_1.0x_100pct_centre.jpg (960 x 1024 px, 189 KB), images/CAM-MODE-06_beauty_1.0x_100pct_corner.jpg (960 x 1024 px, 187 KB)
- **Full-size files:** CAM-MODE-06_beauty_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### CAM-MODE-07: RAW HDR mode takes a photo

- **Status:** Fail, 7182 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:33
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode RAW HDR; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to RAW HDR 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A RAW HDR photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** RAW HDR at 1x: no photo, The RAW burst could not be captured
- **Timings:** bind 2744 ms; zoom apply 0 ms; shutter to saved 3494 ms; merge 28314 ms; save 4667 ms
- **Measured:** silent 0; memory java mb 38.52; memory java change mb -2.26; memory native mb 319; memory native change mb 38.59; screen frames 65; screen dropped frames 353; screen longest frame ms 2117
- **Problem:** No photo: The RAW burst could not be captured
- **Remark:** App log, error: [CameraEngine] RAW burst frame failed (code 1) | androidx.camera.core.ImageCaptureException: Image with an unsupported format was used

#### CAM-ZOOM-01: Photo at 0.6x

- **Status:** Skipped, 2 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:40
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 0.6x
- **Steps:** 1. Switch to Photo 2. Set zoom to 0.6x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 0.6x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 38.56; memory java change mb 0; memory native mb 319; memory native change mb -0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 0.6x is outside it

#### CAM-ZOOM-02: Photo at 1x

- **Status:** Warning, 5571 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:40
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 1x
- **Steps:** 1. Switch to Photo 2. Set zoom to 1x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 1x from the right lens
- **Actual:** Photo at 1x: 1.2 MP photo, saved in 2710 ms, brightness 100, 0.0% clipped
- **Timings:** bind 1023 ms; zoom apply 0 ms; shutter to frames 1949 ms; shutter to saved 2710 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 100; contrast std 47.63; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.02; shutter to saved ms 2710; silent 0; memory java mb 40.16; memory java change mb 1.57; memory native mb 324; memory native change mb 4.97; screen frames 174; screen dropped frames 147; screen longest frame ms 467
- **Problem:** Took 2710 ms to save (aim under 1500 ms)
- **Remark:** Saved as JPEG
- **Remark:** JPEG
- **Remark:** Noise 47.6
- **Remark:** App log, error: [CameraEngine] RAW burst frame failed (code 1) | androidx.camera.core.ImageCaptureException: Failed to update Exif data
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/25 in 1939 ms (lag 1814 ms)
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 1949 ms, finished in 691 ms (look 685 ms)
- **Pictures:** images/CAM-ZOOM-02_photo_1.0x.jpg (768 x 1024 px, 87 KB), images/CAM-ZOOM-02_photo_1.0x_100pct_centre.jpg (960 x 1024 px, 185 KB), images/CAM-ZOOM-02_photo_1.0x_100pct_corner.jpg (960 x 1024 px, 182 KB)
- **Full-size files:** CAM-ZOOM-02_photo_1.0x.jpg (960 x 1280 px, 220 KB, JPG)

#### CAM-ZOOM-03: Photo at 2x

- **Status:** Skipped, 3 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 2x
- **Steps:** 1. Switch to Photo 2. Set zoom to 2x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 2x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.19; memory java change mb 0; memory native mb 324; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 2x is outside it

#### CAM-ZOOM-04: Photo at 3x

- **Status:** Skipped, 34 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 3x
- **Steps:** 1. Switch to Photo 2. Set zoom to 3x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 3x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.22; memory java change mb 0; memory native mb 324; memory native change mb 0.003; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 3x is outside it

#### CAM-ZOOM-05: Photo at 5x

- **Status:** Skipped, 23 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 5x
- **Steps:** 1. Switch to Photo 2. Set zoom to 5x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 5x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.26; memory java change mb 0; memory native mb 324; memory native change mb 0.003; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 5x is outside it

#### CAM-ZOOM-06: Photo at 10x

- **Status:** Skipped, 1 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 10x
- **Steps:** 1. Switch to Photo 2. Set zoom to 10x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 10x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.32; memory java change mb 0; memory native mb 324; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 10x is outside it

#### CAM-ZOOM-07: Photo at 30x

- **Status:** Skipped, 2 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 30x
- **Steps:** 1. Switch to Photo 2. Set zoom to 30x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 30x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.35; memory java change mb 0.033; memory native mb 324; memory native change mb 0.003; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 30x is outside it

#### CAM-ZOOM-08: Photo at 100x

- **Status:** Skipped, 23 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 100x
- **Steps:** 1. Switch to Photo 2. Set zoom to 100x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 100x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.35; memory java change mb 0; memory native mb 324; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 100x is outside it

#### CAM-RAWZ-01: RAW HDR at 3x

- **Status:** Skipped, 5 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode RAW HDR; zoom 3x
- **Steps:** 1. Switch to RAW HDR 2. Set zoom to 3x 3. Press the shutter 4. Check the merged photo
- **Expected:** The RAW burst is merged into a clean photo at 3x
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.39; memory java change mb 0; memory native mb 324; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 3x is outside it

#### CAM-RAWZ-02: RAW HDR at 5x

- **Status:** Skipped, 2 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode RAW HDR; zoom 5x
- **Steps:** 1. Switch to RAW HDR 2. Set zoom to 5x 3. Press the shutter 4. Check the merged photo
- **Expected:** The RAW burst is merged into a clean photo at 5x
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 40.42; memory java change mb 0; memory native mb 324; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 5x is outside it

#### CAM-FRONT-01: Front camera takes a selfie

- **Status:** Fail, 18846 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:29:46
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Photo; lens front
- **Steps:** 1. Switch to the front camera 2. Switch to Photo 3. Press the shutter 4. Switch back to the back camera
- **Expected:** A selfie is saved and the camera returns to the back lens
- **Actual:** Front camera: 2.8 MP photo, saved in 15977 ms, brightness 165, 2.7% clipped
- **Timings:** bind 0 ms; zoom apply 1 ms; shutter to frames 13670 ms; shutter to saved 15977 ms
- **Measured:** width px 1440; height px 1920; megapixels 2.76; mean luma 165; contrast std 66.37; saturation 0.474; clip high pct 2.72; clip low pct 0; sharpness 0.858; shutter to saved ms 15977; silent 0; memory java mb 40.46; memory java change mb 0.004; memory native mb 320; memory native change mb -3.98; screen frames 769; screen dropped frames 313; screen longest frame ms 617
- **Problem:** Took 15977 ms to save (aim under 1500 ms)
- **Remark:** Lens 4
- **Remark:** Saved as JPEG
- **Remark:** JPEG
- **Remark:** Noise 66.4
- **Remark:** App log, warn: [CameraEngine] Camera state CLOSING error=4 STREAM_CONFIG
- **Remark:** App log, warn: [CameraEngine] Camera refused to stream lens=4 uhdr=false gpu=false fmt=JPEG; retrying the same configuration in 300 ms
- **Remark:** App log, warn: [CameraEngine] Camera state CLOSING error=4 STREAM_CONFIG
- **Remark:** App log, warn: [CameraEngine] Camera refused lens=4 uhdr=false gpu=false fmt=JPEG twice in a row; gave up on it until another configuration streams, switching to one it accepts
- **Remark:** App log, warn: [CameraEngine] Using fallback without lens lock 4
- **Remark:** App log, warn: [CameraViewModel] Viewfinder stalled for 3500 ms; rebinding the camera
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/26 in 7900 ms (lag 7673 ms)
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 13670 ms, finished in 2266 ms (look 2261 ms)
- **Pictures:** images/CAM-FRONT-01_photo_1.0x.jpg (768 x 1024 px, 19 KB), images/CAM-FRONT-01_photo_1.0x_100pct_centre.jpg (1024 x 1024 px, 21 KB), images/CAM-FRONT-01_photo_1.0x_100pct_corner.jpg (1024 x 1024 px, 15 KB)
- **Full-size files:** CAM-FRONT-01_photo_1.0x.jpg (1440 x 1920 px, 39 KB, JPG)

#### CAM-SWITCH-01: Mode switching speed

- **Status:** Pass, 3253 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:05
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Switch through every mode on the strip 2. Time how long each switch takes until the camera is ready again
- **Expected:** Every switch is ready in under 1.2 s
- **Actual:** 7 switches, 464 ms on average, slowest raw_hdr at 1038 ms
- **Timings:** to beauty 419 ms; to auto 740 ms; to photo 288 ms; to video 536 ms; to pro 228 ms; to pro video 1 ms; to raw hdr 1038 ms
- **Measured:** average ms 464; switches 7; memory java mb 53.31; memory java change mb 12.79; memory native mb 348; memory native change mb 27.77; screen frames 12; screen dropped frames 152; screen longest frame ms 500

#### CAM-VID-01: Video records a clip

- **Status:** Pass, 4991 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:08
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Video; length 3 s
- **Steps:** 1. Switch to Video 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Video: clip saved, started in 665 ms, saved 0 ms after stop
- **Timings:** start recording 665 ms; stop to saved 0 ms
- **Measured:** silent 0; start recording ms 665; stop to saved ms 0; memory java mb 41.14; memory java change mb -12.21; memory native mb 316; memory native change mb -31.85; screen frames 164; screen dropped frames 135; screen longest frame ms 250
- **Remark:** Recorded 3 s; the recorder reported the file finished
- **Remark:** App log, warn: [CameraEngine] Camera state CLOSING error=4 STREAM_CONFIG
- **Remark:** App log, warn: [CameraEngine] Camera refused to stream lens=4 uhdr=false gpu=true fmt=JPEG; retrying the same configuration in 300 ms
- **Remark:** App log, warn: [CameraViewModel] Viewfinder stalled for 3501 ms; rebinding the camera
- **Remark:** App log, error: [CameraEngine] Recording finalized with error 4 (camera stopped delivering frames) after 0.0 s, ended by the recorder (camera stopped delivering frames) | java.lang.RuntimeException: The video frame producer became inactive before any data was received.

#### CAM-VID-02: Pro video records a clip

- **Status:** Pass, 5256 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:13
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Pro video; length 3 s
- **Steps:** 1. Switch to Pro video 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Pro video: clip saved, started in 3 ms, saved 1215 ms after stop
- **Timings:** start recording 3 ms; stop to saved 1215 ms
- **Measured:** silent 0; start recording ms 3; stop to saved ms 1215; memory java mb 46.04; memory java change mb 4.87; memory native mb 316; memory native change mb 0.419; screen frames 76; screen dropped frames 224; screen longest frame ms 233
- **Remark:** Recorded 3 s; the recorder reported the file finished

#### CAM-VID-03: Slow motion records a clip

- **Status:** Skipped, 5 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:19
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Slow motion; length 3 s
- **Steps:** 1. Switch to Slow motion 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Slow motion isn't offered on this phone
- **Measured:** memory java mb 46.07; memory java change mb 0.033; memory native mb 316; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The phone lacks what Slow motion needs

#### CAM-PANO-01: Panorama is offered

- **Status:** Pass, 1 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:19
- **Kind:** Functional; severity if it fails: P3 cosmetic
- **Config:** mode Panorama
- **Steps:** 1. Check Panorama is on the mode strip and can be selected
- **Expected:** Panorama can be selected; the sweep itself needs the phone to turn, so it is left for a hand test
- **Actual:** Panorama is on the mode strip
- **Measured:** memory java mb 46.07; memory java change mb 0; memory native mb 316; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The sweep needs the phone to turn: test it by hand

#### PRO-LIVE-01: Pro: ISO 200 to 800 shows at once

- **Status:** Pass, 1528 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:19
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change ISO 200 to 800
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: ISO 200 to 800 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 48.81; memory java change mb 2.70; memory native mb 329; memory native change mb 13.26; screen frames 37; screen dropped frames 47; screen longest frame ms 200
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-02: Pro: Shutter 1/100 to 1/30 s shows at once

- **Status:** Pass, 920 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:20
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change Shutter 1/100 to 1/30 s
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Shutter 1/100 to 1/30 s 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 49.01; memory java change mb 0.164; memory native mb 329; memory native change mb 0.073; screen frames 34; screen dropped frames 20; screen longest frame ms 167
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-03: Pro: ISO and shutter together (ISO 1600, 1/500 s) shows at once

- **Status:** Pass, 912 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:21
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change ISO and shutter together (ISO 1600, 1/500 s)
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: ISO and shutter together (ISO 1600, 1/500 s) 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 49.23; memory java change mb 0.197; memory native mb 329; memory native change mb 0.071; screen frames 40; screen dropped frames 14; screen longest frame ms 117
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-04: Pro: A quick turn through eight ISO stops shows at once

- **Status:** Pass, 1346 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:22
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change A quick turn through eight ISO stops
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: A quick turn through eight ISO stops 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 49.63; memory java change mb 0.393; memory native mb 330; memory native change mb 0.096; screen frames 55; screen dropped frames 22; screen longest frame ms 83.33
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-05: Pro: EV +1 with the shutter on Auto shows at once

- **Status:** Pass, 936 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:23
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change EV +1 with the shutter on Auto
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: EV +1 with the shutter on Auto 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 49.89; memory java change mb 0.197; memory native mb 330; memory native change mb 0.074; screen frames 46; screen dropped frames 7; screen longest frame ms 100
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-06: Pro: Shutter 1/125 to 1/250 s with ISO on Auto shows at once

- **Status:** Pass, 909 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:24
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change Shutter 1/125 to 1/250 s with ISO on Auto
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Shutter 1/125 to 1/250 s with ISO on Auto 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 50.09; memory java change mb 0.197; memory native mb 330; memory native change mb 0.062; screen frames 35; screen dropped frames 20; screen longest frame ms 117
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-07: Pro: ISO change at a 1/4 s shutter shows at once

- **Status:** Pass, 909 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:25
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change ISO change at a 1/4 s shutter
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: ISO change at a 1/4 s shutter 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 50.38; memory java change mb 0.262; memory native mb 330; memory native change mb 0.071; screen frames 32; screen dropped frames 21; screen longest frame ms 117
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-08: Pro: Manual focus to 50 cm shows at once

- **Status:** Fail, 5914 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:26
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change Manual focus to 50 cm
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Manual focus to 50 cm 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Pro: Manual focus to 50 cm shows at once: focus 0.1 D never showed in the viewfinder
- **Measured:** iso 200; shutter ms 10; focus diopters 2; memory java mb 51.46; memory java change mb 1.05; memory native mb 330; memory native change mb 0.575; screen frames 256; screen dropped frames 91; screen longest frame ms 150
- **Problem:** Not shown after 5 s (turned 1 ms after the first stop)
- **Remark:** Frames ran at: ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-09: Pro: Back to Auto shows at once

- **Status:** Pass, 903 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-25 14:30:32
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change Back to Auto
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Back to Auto 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 51.69; memory java change mb 0.131; memory native mb 330; memory native change mb 0.070; screen frames 40; screen dropped frames 14; screen longest frame ms 167
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

### Presets

#### PRE-CHK-01: Daily: settings work on this phone

- **Status:** Pass, 5 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:33
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Daily: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 51.79; memory java change mb 0.033; memory native mb 330; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-01: Daily: colour on the sample photos

- **Status:** Pass, 1449 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Daily: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 30.58; memory java change mb -21.24; memory native mb 309; memory native change mb -21.69; screen frames 33; screen dropped frames 7; screen longest frame ms 133
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-01_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-02: Daylight RAW: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:35
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Daylight RAW: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 30.71; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera has no Daylight white balance, so it is automatic

#### PRE-RND-02: Daylight RAW: colour on the sample photos

- **Status:** Pass, 346 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Daylight RAW: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 40.04; memory java change mb 9.30; memory native mb 309; memory native change mb 0.030; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-02_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-03: Portrait 3x: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:35
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Portrait 3x: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 40.17; memory java change mb 0.098; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Portrait processing isn't offered on this camera, so a standard photo is taken
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-03: Portrait 3x: colour on the sample photos

- **Status:** Pass, 414 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Portrait 3x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 39.59; memory java change mb -0.618; memory native mb 309; memory native change mb -0.048; screen frames 19; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-03_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-04: Night: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:35
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 39.72; memory java change mb 0.098; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Night processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-04: Night: colour on the sample photos

- **Status:** Pass, 348 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 44.52; memory java change mb 4.77; memory native mb 309; memory native change mb 0.005; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-04_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-05: Tripod night RAW: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:36
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Tripod night RAW: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 44.66; memory java change mb 0.098; memory native mb 309; memory native change mb 0.009; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-05: Tripod night RAW: colour on the sample photos

- **Status:** Pass, 324 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Tripod night RAW: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 34.99; memory java change mb -9.70; memory native mb 308; memory native change mb -0.367; screen frames 13; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-05_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-06: Action: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:36
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Action: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 35.12; memory java change mb 0.098; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-06: Action: colour on the sample photos

- **Status:** Pass, 360 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Action: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 42.79; memory java change mb 7.63; memory native mb 308; memory native change mb 0.016; screen frames 18; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-06_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-07: Zoom 5x: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:37
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Zoom 5x: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 42.92; memory java change mb 0.098; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 5x is outside this camera's range, so 1x is used

#### PRE-RND-07: Zoom 5x: colour on the sample photos

- **Status:** Pass, 337 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Zoom 5x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 37.36; memory java change mb -5.59; memory native mb 308; memory native change mb -0.013; screen frames 16; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-07_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-08: Video 4K30: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:37
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Video 4K30: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 37.50; memory java change mb 0.098; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-08: Video 4K30: colour on the sample photos

- **Status:** Pass, 323 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Video 4K30: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 49.62; memory java change mb 12.09; memory native mb 308; memory native change mb -0.001; screen frames 16; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-08_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-09: Golden hour: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:37
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Golden hour: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 49.75; memory java change mb 0.098; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera has no Daylight white balance, so it is automatic

#### PRE-RND-09: Golden hour: colour on the sample photos

- **Status:** Pass, 1816 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Golden hour: 5 of 5 pictures fine (chart: change 14.4, brightness 125 to 131, contrast 74 to 74, saturation 0.18 to 0.30)
- **Timings:** render chart 251 ms; render astronaut 450 ms; render coffee 297 ms; render chelsea 230 ms; render rocket 293 ms
- **Measured:** chart change rmse 14.41; chart mean luma before 125; chart mean luma after 131; chart contrast before 73.52; chart contrast after 74.04; chart saturation before 0.183; chart saturation after 0.298; chart warmth shift 23.50; chart clip high before pct 0.063; chart clip high after pct 0.355; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 92.36; chart shadow detail kept pct 99.34; chart ramp step before 1.00; chart ramp step after 1.30; chart skin hue drift deg 0.597; astronaut change rmse 10.37; astronaut mean luma before 113; astronaut mean luma after 120; astronaut contrast before 75.37; astronaut contrast after 77.55; astronaut saturation before 0.357; astronaut saturation after 0.402; astronaut warmth shift 14.28; astronaut clip high before pct 0.861; astronaut clip high after pct 1.04; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.49; coffee change rmse 11.23; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 60.04; coffee saturation before 0.727; coffee saturation after 0.743; coffee warmth shift 14.75; coffee clip high before pct 0.270; coffee clip high after pct 0.022; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.100; chelsea change rmse 12.54; chelsea mean luma before 117; chelsea mean luma after 129; chelsea contrast before 32.14; chelsea contrast after 34.03; chelsea saturation before 0.432; chelsea saturation after 0.446; chelsea warmth shift 9.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.974; rocket change rmse 7.38; rocket mean luma before 56.39; rocket mean luma after 60.66; rocket contrast before 32.30; rocket contrast after 33.64; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift 13.58; rocket clip high before pct 0.298; rocket clip high after pct 0.344; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.370; speed mp per s 0.588; memory java mb 45.26; memory java change mb -4.52; memory native mb 308; memory native change mb -0.003; screen frames 104; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Look Golden hour, filter strength 60.00%, skin protection on
- **Pictures:** images/PRE-RND-09_results.png (1109 x 160 px, 327 KB)

#### PRE-CHK-10: Landscape: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:39
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Landscape: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.41; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-10: Landscape: colour on the sample photos

- **Status:** Pass, 358 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Landscape: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 43.00; memory java change mb -2.44; memory native mb 308; memory native change mb -0.029; screen frames 15; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-10_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-11: Architecture 0.6x: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:39
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Architecture 0.6x: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 43.09; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 0.6x is outside this camera's range, so 1x is used

#### PRE-RND-11: Architecture 0.6x: colour on the sample photos

- **Status:** Pass, 333 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Architecture 0.6x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 47.47; memory java change mb 4.31; memory native mb 308; memory native change mb -0.049; screen frames 16; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-11_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-12: Portrait 3x warm: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:40
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Portrait 3x warm: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 47.60; memory java change mb 0.098; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-12: Portrait 3x warm: colour on the sample photos

- **Status:** Pass, 3335 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Portrait 3x warm: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 459 ms; render astronaut 896 ms; render coffee 635 ms; render chelsea 455 ms; render rocket 591 ms
- **Measured:** chart change rmse 18.87; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.05; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.91; chart clip high before pct 0.063; chart clip high after pct 0.007; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 85.85; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 14.00; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.78; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 13.85; astronaut clip high before pct 0.861; astronaut clip high after pct 0.320; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.52; coffee change rmse 13.39; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.35; coffee saturation before 0.727; coffee saturation after 0.683; coffee warmth shift 7.32; coffee clip high before pct 0.270; coffee clip high after pct 0.327; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.509; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.63; rocket mean luma before 56.39; rocket mean luma after 66.46; rocket contrast before 32.30; rocket contrast after 30.55; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.70; rocket clip high before pct 0.298; rocket clip high after pct 0.295; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.290; memory java mb 41.85; memory java change mb -5.79; memory native mb 308; memory native change mb -0.003; screen frames 194; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Look Warm film, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-12_results.png (1109 x 160 px, 345 KB)

#### PRE-CHK-13: Food: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Food: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 41.98; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 2x is outside this camera's range, so 1x is used

#### PRE-RND-13: Food: colour on the sample photos

- **Status:** Pass, 1872 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:43
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Food: 5 of 5 pictures fine (chart: change 20.1, brightness 125 to 134, contrast 74 to 79, saturation 0.18 to 0.30)
- **Timings:** render chart 256 ms; render astronaut 481 ms; render coffee 297 ms; render chelsea 256 ms; render rocket 298 ms
- **Measured:** chart change rmse 20.15; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 79.28; chart saturation before 0.183; chart saturation after 0.303; chart warmth shift 21.74; chart clip high before pct 0.063; chart clip high after pct 5.96; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 66.48; chart shadow detail kept pct 87.03; chart ramp step before 1.00; chart ramp step after 1.70; chart skin hue drift deg 1.15; astronaut change rmse 17.25; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.94; astronaut saturation before 0.357; astronaut saturation after 0.407; astronaut warmth shift 15.20; astronaut clip high before pct 0.861; astronaut clip high after pct 6.84; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 1.05; coffee change rmse 20.15; coffee mean luma before 98.31; coffee mean luma after 115; coffee contrast before 58.28; coffee contrast after 64.39; coffee saturation before 0.727; coffee saturation after 0.762; coffee warmth shift 23.67; coffee clip high before pct 0.270; coffee clip high after pct 7.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.567; chelsea change rmse 23.95; chelsea mean luma before 117; chelsea mean luma after 140; chelsea contrast before 32.14; chelsea contrast after 37.77; chelsea saturation before 0.432; chelsea saturation after 0.453; chelsea warmth shift 16.13; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.30; rocket change rmse 8.55; rocket mean luma before 56.39; rocket mean luma after 56.68; rocket contrast before 32.30; rocket contrast after 38.04; rocket saturation before 0.623; rocket saturation after 0.680; rocket warmth shift -3.12; rocket clip high before pct 0.298; rocket clip high after pct 0.836; rocket clip low before pct 0.090; rocket clip low after pct 0.074; rocket skin hue drift deg 0.169; speed mp per s 0.561; memory java mb 45.68; memory java change mb 3.67; memory native mb 308; memory native change mb -0.003; screen frames 106; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** 6.0% more of the picture reaches full brightness in one colour channel
- **Remark:** 7.4% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Fresh food, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-13_results.png (1109 x 160 px, 334 KB)

#### PRE-CHK-14: Close-up / macro: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:45
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Close-up / macro: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.78; memory java change mb 0.033; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-14: Close-up / macro: colour on the sample photos

- **Status:** Pass, 335 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Close-up / macro: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 38.59; memory java change mb -7.25; memory native mb 308; memory native change mb -0.023; screen frames 15; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-14_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-15: Concert: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:45
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Concert: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 38.72; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 2x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-15: Concert: colour on the sample photos

- **Status:** Pass, 351 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Concert: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 47.42; memory java change mb 8.67; memory native mb 308; memory native change mb -0.029; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-15_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-16: Kids & pets: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:46
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Kids & pets: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 47.55; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-16: Kids & pets: colour on the sample photos

- **Status:** Pass, 337 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Kids & pets: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 37.08; memory java change mb -10.51; memory native mb 308; memory native change mb -0.021; screen frames 16; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-16_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-17: Night city: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:46
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge SMART; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night city: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 37.21; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-17: Night city: colour on the sample photos

- **Status:** Pass, 1826 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge SMART; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night city: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 244 ms; render astronaut 452 ms; render coffee 299 ms; render chelsea 234 ms; render rocket 310 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 77.99; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.54; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.79; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.11; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.51; astronaut clip high before pct 0.861; astronaut clip high after pct 0.003; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.09; coffee mean luma before 98.31; coffee mean luma after 84.17; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.21; coffee clip high before pct 0.270; coffee clip high after pct 0.036; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.960; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.46; rocket contrast before 32.30; rocket contrast after 31.94; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.49; rocket clip high before pct 0.298; rocket clip high after pct 0.310; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.577; memory java mb 41.54; memory java change mb 4.30; memory native mb 308; memory native change mb -0.017; screen frames 104; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Night tungsten, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-17_results.png (1109 x 160 px, 324 KB)

#### PRE-CHK-18: Selfie natural: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:48
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie natural: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 41.67; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-18: Selfie natural: colour on the sample photos

- **Status:** Pass, 335 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:48
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie natural: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 30.81; memory java change mb -10.90; memory native mb 308; memory native change mb -0.024; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-18_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-19: Selfie bright: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:48
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie bright: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 30.91; memory java change mb 0.033; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-19: Selfie bright: colour on the sample photos

- **Status:** Pass, 2154 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:50
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie bright: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 535 ms; render astronaut 455 ms; render coffee 351 ms; render chelsea 225 ms; render rocket 292 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.564; memory java mb 52.92; memory java change mb 9.65; memory native mb 309; memory native change mb -0.348; screen frames 226; screen dropped frames 11; screen longest frame ms 117
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-19_results.png (1109 x 160 px, 331 KB)

#### PRE-CHK-20: Selfie warm glow: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:52
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie warm glow: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 53.05; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-20: Selfie warm glow: colour on the sample photos

- **Status:** Pass, 1865 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:52
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie warm glow: 5 of 5 pictures fine (chart: change 24.0, brightness 125 to 134, contrast 74 to 74, saturation 0.18 to 0.36)
- **Timings:** render chart 265 ms; render astronaut 446 ms; render coffee 312 ms; render chelsea 235 ms; render rocket 302 ms
- **Measured:** chart change rmse 24.01; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 74.48; chart saturation before 0.183; chart saturation after 0.362; chart warmth shift 39.17; chart clip high before pct 0.063; chart clip high after pct 5.48; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 86.95; chart shadow detail kept pct 98.76; chart ramp step before 1.00; chart ramp step after 1.51; chart skin hue drift deg 0.924; astronaut change rmse 17.27; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 79.09; astronaut saturation before 0.357; astronaut saturation after 0.431; astronaut warmth shift 23.81; astronaut clip high before pct 0.861; astronaut clip high after pct 3.94; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.09; coffee change rmse 18.71; coffee mean luma before 98.31; coffee mean luma after 114; coffee contrast before 58.28; coffee contrast after 61.31; coffee saturation before 0.727; coffee saturation after 0.753; coffee warmth shift 24.58; coffee clip high before pct 0.270; coffee clip high after pct 3.86; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.145; chelsea change rmse 20.89; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 35.31; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 16.47; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.33; rocket change rmse 12.30; rocket mean luma before 56.39; rocket mean luma after 63.51; rocket contrast before 32.30; rocket contrast after 34.58; rocket saturation before 0.623; rocket saturation after 0.429; rocket warmth shift 22.64; rocket clip high before pct 0.298; rocket clip high after pct 0.663; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.336; speed mp per s 0.577; memory java mb 47.25; memory java change mb -5.83; memory native mb 309; memory native change mb -0.011; screen frames 108; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** 3.1% more of the picture reaches full brightness in one colour channel
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Golden hour, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-20_results.png (1109 x 160 px, 328 KB)

#### PRE-CHK-21: Selfie portrait: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie portrait: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 47.38; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Portrait processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-21: Selfie portrait: colour on the sample photos

- **Status:** Pass, 375 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:54
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie portrait: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 39.29; memory java change mb -8.13; memory native mb 308; memory native change mb -0.022; screen frames 18; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-21_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-22: Selfie beauty: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie beauty: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 39.42; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-22: Selfie beauty: colour on the sample photos

- **Status:** Pass, 1817 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:54
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie beauty: 5 of 5 pictures fine (chart: change 21.6, brightness 125 to 139, contrast 74 to 71, saturation 0.18 to 0.22)
- **Timings:** render chart 254 ms; render astronaut 450 ms; render coffee 297 ms; render chelsea 230 ms; render rocket 295 ms
- **Measured:** chart change rmse 21.59; chart mean luma before 125; chart mean luma after 139; chart contrast before 73.52; chart contrast after 70.90; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift 17.50; chart clip high before pct 0.063; chart clip high after pct 0.353; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 66.70; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.648; astronaut change rmse 21.28; astronaut mean luma before 113; astronaut mean luma after 132; astronaut contrast before 75.37; astronaut contrast after 75.24; astronaut saturation before 0.357; astronaut saturation after 0.333; astronaut warmth shift 11.25; astronaut clip high before pct 0.861; astronaut clip high after pct 4.46; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.361; coffee change rmse 27.11; coffee mean luma before 98.31; coffee mean luma after 124; coffee contrast before 58.28; coffee contrast after 56.65; coffee saturation before 0.727; coffee saturation after 0.642; coffee warmth shift 10.44; coffee clip high before pct 0.270; coffee clip high after pct 4.42; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.41; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.29; rocket mean luma before 56.39; rocket mean luma after 70.73; rocket contrast before 32.30; rocket contrast after 34.14; rocket saturation before 0.623; rocket saturation after 0.507; rocket warmth shift 6.67; rocket clip high before pct 0.298; rocket clip high after pct 0.646; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.136; speed mp per s 0.587; memory java mb 43.67; memory java change mb 4.22; memory native mb 309; memory native change mb 0.016; screen frames 104; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.1% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Soft glow, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-22_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-23: Selfie night: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:56
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie night: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 43.80; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Night processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-23: Selfie night: colour on the sample photos

- **Status:** Pass, 352 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:56
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie night: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 50.53; memory java change mb 6.69; memory native mb 309; memory native change mb -0.005; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-23_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-24: Reels 1080p: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:56
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Reels 1080p: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 50.66; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-24: Reels 1080p: colour on the sample photos

- **Status:** Pass, 1848 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:56
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Reels 1080p: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 267 ms; render astronaut 458 ms; render coffee 316 ms; render chelsea 231 ms; render rocket 296 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.574; memory java mb 40.18; memory java change mb -10.51; memory native mb 309; memory native change mb -0.004; screen frames 106; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-24_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-25: Vlog selfie: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:58
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vlog selfie: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 40.31; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-25: Vlog selfie: colour on the sample photos

- **Status:** Pass, 1847 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:30:58
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vlog selfie: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 267 ms; render astronaut 445 ms; render coffee 294 ms; render chelsea 242 ms; render rocket 308 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.579; memory java mb 52.95; memory java change mb 12.61; memory native mb 309; memory native change mb -0.001; screen frames 106; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-25_results.png (1109 x 160 px, 331 KB)

#### PRE-CHK-26: Cinematic 24: settings work on this phone

- **Status:** Pass, 7 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:00
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic 24: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 53.09; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-26: Cinematic 24: colour on the sample photos

- **Status:** Pass, 1842 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:00
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic 24: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 121, contrast 74 to 79, saturation 0.18 to 0.35)
- **Timings:** render chart 265 ms; render astronaut 449 ms; render coffee 295 ms; render chelsea 231 ms; render rocket 308 ms
- **Measured:** chart change rmse 21.52; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 78.88; chart saturation before 0.183; chart saturation after 0.348; chart warmth shift -6.27; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 77.72; chart shadow detail kept pct 57.70; chart ramp step before 1.00; chart ramp step after 1.65; chart skin hue drift deg 0.633; astronaut change rmse 14.29; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 80.87; astronaut saturation before 0.357; astronaut saturation after 0.420; astronaut warmth shift 10.52; astronaut clip high before pct 0.861; astronaut clip high after pct 0.567; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.00; coffee change rmse 12.16; coffee mean luma before 98.31; coffee mean luma after 97.98; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.768; coffee warmth shift 4.72; coffee clip high before pct 0.270; coffee clip high after pct 1.06; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.82; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.01; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.02; rocket change rmse 30.95; rocket mean luma before 56.39; rocket mean luma after 36.03; rocket contrast before 32.30; rocket contrast after 34.29; rocket saturation before 0.623; rocket saturation after 0.872; rocket warmth shift 8.55; rocket clip high before pct 0.298; rocket clip high after pct 0.469; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.19; speed mp per s 0.582; memory java mb 46.75; memory java change mb -6.37; memory native mb 309; memory native change mb -0.002; screen frames 105; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Remark:** Look Teal & orange, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-26_results.png (1109 x 160 px, 323 KB)

#### PRE-CHK-27: Cinematic flat: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:02
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic flat: works, with 5 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 5; memory java mb 46.88; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera can't record HDR (HLG) video, so it records standard video
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-27: Cinematic flat: colour on the sample photos

- **Status:** Pass, 1854 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:02
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic flat: 5 of 5 pictures fine (chart: change 22.2, brightness 125 to 125, contrast 74 to 53, saturation 0.18 to 0.14)
- **Timings:** render chart 259 ms; render astronaut 453 ms; render coffee 300 ms; render chelsea 239 ms; render rocket 308 ms
- **Measured:** chart change rmse 22.22; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 52.90; chart saturation before 0.183; chart saturation after 0.136; chart warmth shift -3.32; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.63; chart shadow detail kept pct 80.21; chart ramp step before 1.00; chart ramp step after 0.966; chart skin hue drift deg 0.239; astronaut change rmse 23.68; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 53.84; astronaut saturation before 0.357; astronaut saturation after 0.240; astronaut warmth shift -12.73; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.104; coffee change rmse 24.20; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 41.19; coffee saturation before 0.727; coffee saturation after 0.515; coffee warmth shift -30.31; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.429; chelsea change rmse 12.97; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 22.57; chelsea saturation before 0.432; chelsea saturation after 0.315; chelsea warmth shift -16.98; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.281; rocket change rmse 21.92; rocket mean luma before 56.39; rocket mean luma after 76.44; rocket contrast before 32.30; rocket contrast after 23.51; rocket saturation before 0.623; rocket saturation after 0.409; rocket warmth shift 7.54; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.175; speed mp per s 0.574; memory java mb 43.81; memory java change mb -3.10; memory native mb 309; memory native change mb -0.026; screen frames 106; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Look Flat, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-27_results.png (1109 x 160 px, 292 KB)

#### PRE-CHK-28: Cinematic night: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:04
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic night: works, with 5 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 5; memory java mb 43.94; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera has no Tungsten white balance, so it is automatic
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-28: Cinematic night: colour on the sample photos

- **Status:** Pass, 1792 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:04
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic night: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 244 ms; render astronaut 454 ms; render coffee 297 ms; render chelsea 227 ms; render rocket 294 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 77.99; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.54; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.79; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.11; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.51; astronaut clip high before pct 0.861; astronaut clip high after pct 0.003; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.09; coffee mean luma before 98.31; coffee mean luma after 84.17; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.21; coffee clip high before pct 0.270; coffee clip high after pct 0.036; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.960; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.46; rocket contrast before 32.30; rocket contrast after 31.94; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.49; rocket clip high before pct 0.298; rocket clip high after pct 0.310; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.587; memory java mb 35.09; memory java change mb -8.88; memory native mb 309; memory native change mb 0.010; screen frames 104; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Night tungsten, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-28_results.png (1109 x 160 px, 324 KB)

#### PRE-CHK-29: Smooth 60: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:05
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Smooth 60: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 35.22; memory java change mb 0.098; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 60 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-29: Smooth 60: colour on the sample photos

- **Status:** Pass, 349 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:05
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Smooth 60: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 48.01; memory java change mb 12.75; memory native mb 309; memory native change mb 0.001; screen frames 17; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-29_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-30: Slow-mo 240: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:06
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Slow-mo 240: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3; memory java mb 48.14; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 240 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-30: Slow-mo 240: colour on the sample photos

- **Status:** Pass, 341 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:06
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Slow-mo 240: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 50.78; memory java change mb 2.61; memory native mb 309; memory native change mb -0.003; screen frames 15; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-30_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-31: Slow-mo 120: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:06
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Slow-mo 120: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3; memory java mb 50.88; memory java change mb 0.033; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 120 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-31: Slow-mo 120: colour on the sample photos

- **Status:** Pass, 365 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:06
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Slow-mo 120: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 31.49; memory java change mb -19.45; memory native mb 309; memory native change mb -0.009; screen frames 17; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-31_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-32: Beauty portrait: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:06
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Beauty portrait: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 31.62; memory java change mb 0.098; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-32: Beauty portrait: colour on the sample photos

- **Status:** Pass, 1845 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:06
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Beauty portrait: 5 of 5 pictures fine (chart: change 21.6, brightness 125 to 139, contrast 74 to 71, saturation 0.18 to 0.22)
- **Timings:** render chart 252 ms; render astronaut 455 ms; render coffee 295 ms; render chelsea 238 ms; render rocket 295 ms
- **Measured:** chart change rmse 21.59; chart mean luma before 125; chart mean luma after 139; chart contrast before 73.52; chart contrast after 70.90; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift 17.50; chart clip high before pct 0.063; chart clip high after pct 0.353; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 66.70; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.648; astronaut change rmse 21.28; astronaut mean luma before 113; astronaut mean luma after 132; astronaut contrast before 75.37; astronaut contrast after 75.24; astronaut saturation before 0.357; astronaut saturation after 0.333; astronaut warmth shift 11.25; astronaut clip high before pct 0.861; astronaut clip high after pct 4.46; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.361; coffee change rmse 27.11; coffee mean luma before 98.31; coffee mean luma after 124; coffee contrast before 58.28; coffee contrast after 56.65; coffee saturation before 0.727; coffee saturation after 0.642; coffee warmth shift 10.44; coffee clip high before pct 0.270; coffee clip high after pct 4.42; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.41; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.29; rocket mean luma before 56.39; rocket mean luma after 70.73; rocket contrast before 32.30; rocket contrast after 34.14; rocket saturation before 0.623; rocket saturation after 0.507; rocket warmth shift 6.67; rocket clip high before pct 0.298; rocket clip high after pct 0.646; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.136; speed mp per s 0.582; memory java mb 40.96; memory java change mb 9.31; memory native mb 309; memory native change mb 0.002; screen frames 106; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.1% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Soft glow, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-32_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-33: Vivid everyday: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:08
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vivid everyday: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 41.06; memory java change mb 0.033; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-33: Vivid everyday: colour on the sample photos

- **Status:** Pass, 1850 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:08
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vivid everyday: 5 of 5 pictures fine (chart: change 21.4, brightness 125 to 136, contrast 74 to 77, saturation 0.18 to 0.31)
- **Timings:** render chart 249 ms; render astronaut 457 ms; render coffee 310 ms; render chelsea 238 ms; render rocket 304 ms
- **Measured:** chart change rmse 21.44; chart mean luma before 125; chart mean luma after 136; chart contrast before 73.52; chart contrast after 77.32; chart saturation before 0.183; chart saturation after 0.310; chart warmth shift -6.67; chart clip high before pct 0.063; chart clip high after pct 5.37; chart clip low before pct 0.095; chart clip low after pct 0.088; chart highlight detail kept pct 63.90; chart shadow detail kept pct 110; chart ramp step before 1.00; chart ramp step after 1.50; chart skin hue drift deg 0.020; astronaut change rmse 18.34; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.84; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 5.63; astronaut clip high before pct 0.861; astronaut clip high after pct 3.86; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 0.900; coffee change rmse 16.92; coffee mean luma before 98.31; coffee mean luma after 110; coffee contrast before 58.28; coffee contrast after 63.39; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift 22.93; coffee clip high before pct 0.270; coffee clip high after pct 1.76; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.604; chelsea change rmse 20.82; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 36.85; chelsea saturation before 0.432; chelsea saturation after 0.449; chelsea warmth shift 13.49; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.803; rocket change rmse 18.28; rocket mean luma before 56.39; rocket mean luma after 55.48; rocket contrast before 32.30; rocket contrast after 36.98; rocket saturation before 0.623; rocket saturation after 0.837; rocket warmth shift -26.68; rocket clip high before pct 0.298; rocket clip high after pct 0.530; rocket clip low before pct 0.090; rocket clip low after pct 0.079; rocket skin hue drift deg 1.04; speed mp per s 0.570; memory java mb 39.64; memory java change mb -1.49; memory native mb 309; memory native change mb -0.003; screen frames 107; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 3.0% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Vivid pop, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-33_results.png (1109 x 160 px, 334 KB)

#### PRE-CHK-34: True tone: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:10
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** True tone: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 39.77; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-34: True tone: colour on the sample photos

- **Status:** Pass, 1839 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** True tone: 5 of 5 pictures fine (chart: change 20.2, brightness 125 to 121, contrast 74 to 82, saturation 0.18 to 0.33)
- **Timings:** render chart 262 ms; render astronaut 445 ms; render coffee 301 ms; render chelsea 231 ms; render rocket 308 ms
- **Measured:** chart change rmse 20.16; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 82.35; chart saturation before 0.183; chart saturation after 0.327; chart warmth shift 23.93; chart clip high before pct 0.063; chart clip high after pct 2.06; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 74.35; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.67; chart skin hue drift deg 0.576; astronaut change rmse 15.60; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 83.84; astronaut saturation before 0.357; astronaut saturation after 0.438; astronaut warmth shift 14.29; astronaut clip high before pct 0.861; astronaut clip high after pct 1.72; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.21; coffee change rmse 14.52; coffee mean luma before 98.31; coffee mean luma after 95.01; coffee contrast before 58.28; coffee contrast after 65.63; coffee saturation before 0.727; coffee saturation after 0.816; coffee warmth shift 10.88; coffee clip high before pct 0.270; coffee clip high after pct 1.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.472; chelsea change rmse 13.08; chelsea mean luma before 117; chelsea mean luma after 114; chelsea contrast before 32.14; chelsea contrast after 42.46; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 12.78; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.955; rocket change rmse 26.25; rocket mean luma before 56.39; rocket mean luma after 35.46; rocket contrast before 32.30; rocket contrast after 34.87; rocket saturation before 0.623; rocket saturation after 0.806; rocket warmth shift 9.34; rocket clip high before pct 0.298; rocket clip high after pct 0.573; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.095; speed mp per s 0.581; memory java mb 45.01; memory java change mb 5.21; memory native mb 309; memory native change mb -0.000; screen frames 105; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look True tone, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-34_results.png (1109 x 160 px, 329 KB)

#### PRE-CHK-35: Mono street: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:12
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Mono street: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.14; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-35: Mono street: colour on the sample photos

- **Status:** Pass, 3327 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:12
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Mono street: 5 of 5 pictures fine (chart: change 35.4, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 467 ms; render astronaut 938 ms; render coffee 605 ms; render chelsea 463 ms; render rocket 624 ms
- **Measured:** chart change rmse 35.42; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 83.91; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 1.18; chart clip low before pct 0.095; chart clip low after pct 1.33; chart highlight detail kept pct 60.43; chart shadow detail kept pct 50.35; chart ramp step before 1.00; chart ramp step after 3.41; astronaut change rmse 36.23; astronaut mean luma before 113; astronaut mean luma after 118; astronaut contrast before 75.37; astronaut contrast after 85.56; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.659; astronaut clip low before pct 12.36; astronaut clip low after pct 12.35; coffee change rmse 51.56; coffee mean luma before 98.31; coffee mean luma after 100; coffee contrast before 58.28; coffee contrast after 67.14; coffee saturation before 0.727; coffee saturation after 0.000; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.022; coffee clip low before pct 0; coffee clip low after pct 0.003; chelsea change rmse 29.35; chelsea mean luma before 117; chelsea mean luma after 113; chelsea contrast before 32.14; chelsea contrast after 42.69; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.004; rocket change rmse 44.62; rocket mean luma before 56.39; rocket mean luma after 26.76; rocket contrast before 32.30; rocket contrast after 35.73; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.023; rocket clip low before pct 0.090; rocket clip low after pct 0.486; speed mp per s 0.284; memory java mb 43.89; memory java change mb -1.29; memory native mb 309; memory native change mb -0.025; screen frames 197; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (50% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-35_results.png (1109 x 160 px, 207 KB)

#### PRE-CHK-36: Film 400: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:15
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Film 400: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 43.98; memory java change mb 0.033; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-36: Film 400: colour on the sample photos

- **Status:** Pass, 3230 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Film 400: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 422 ms; render astronaut 874 ms; render coffee 590 ms; render chelsea 447 ms; render rocket 592 ms
- **Measured:** chart change rmse 18.87; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.05; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.91; chart clip high before pct 0.063; chart clip high after pct 0.007; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 85.85; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 14.00; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.78; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 13.85; astronaut clip high before pct 0.861; astronaut clip high after pct 0.320; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.52; coffee change rmse 13.39; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.35; coffee saturation before 0.727; coffee saturation after 0.683; coffee warmth shift 7.32; coffee clip high before pct 0.270; coffee clip high after pct 0.327; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.509; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.63; rocket mean luma before 56.39; rocket mean luma after 66.46; rocket contrast before 32.30; rocket contrast after 30.55; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.70; rocket clip high before pct 0.298; rocket clip high after pct 0.295; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.298; memory java mb 48.35; memory java change mb 4.30; memory native mb 309; memory native change mb -0.024; screen frames 190; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Look Warm film, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-36_results.png (1109 x 160 px, 345 KB)

#### PRE-CHK-37: Vivid: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:19
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vivid: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 48.49; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-37: Vivid: colour on the sample photos

- **Status:** Pass, 1799 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:19
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vivid: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 241 ms; render astronaut 450 ms; render coffee 295 ms; render chelsea 227 ms; render rocket 299 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.587; memory java mb 42.48; memory java change mb -6.04; memory native mb 309; memory native change mb 0.016; screen frames 104; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-37_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-38: Muted fade: settings work on this phone

- **Status:** Pass, 2 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:20
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Muted fade: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 42.61; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-38: Muted fade: colour on the sample photos

- **Status:** Pass, 3285 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Muted fade: 5 of 5 pictures fine (chart: change 23.2, brightness 125 to 129, contrast 74 to 56, saturation 0.18 to 0.22)
- **Timings:** render chart 427 ms; render astronaut 901 ms; render coffee 581 ms; render chelsea 456 ms; render rocket 597 ms
- **Measured:** chart change rmse 23.25; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 55.70; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift -0.410; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 70.00; chart shadow detail kept pct 61.86; chart ramp step before 1.00; chart ramp step after 1.60; chart skin hue drift deg 1.16; astronaut change rmse 22.66; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 55.72; astronaut saturation before 0.357; astronaut saturation after 0.315; astronaut warmth shift -7.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.50; coffee change rmse 20.68; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 43.26; coffee saturation before 0.727; coffee saturation after 0.553; coffee warmth shift -19.02; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.028; chelsea change rmse 9.39; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 24.99; chelsea saturation before 0.432; chelsea saturation after 0.364; chelsea warmth shift -8.82; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.29; rocket change rmse 19.99; rocket mean luma before 56.39; rocket mean luma after 75.53; rocket contrast before 32.30; rocket contrast after 23.40; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift -1.79; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.77; speed mp per s 0.295; memory java mb 46.61; memory java change mb 3.96; memory native mb 309; memory native change mb -0.010; screen frames 191; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Look Matte fade, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-38_results.png (1109 x 160 px, 318 KB)

#### PRE-CHK-39: Selfie B&W: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:24
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie B&W: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 46.74; memory java change mb 0.066; memory native mb 309; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-39: Selfie B&W: colour on the sample photos

- **Status:** Pass, 3274 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:24
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie B&W: 5 of 5 pictures fine (chart: change 35.8, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 446 ms; render astronaut 913 ms; render coffee 603 ms; render chelsea 470 ms; render rocket 611 ms
- **Measured:** chart change rmse 35.84; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.48; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.357; chart clip low before pct 0.095; chart clip low after pct 0.365; chart highlight detail kept pct 55.13; chart shadow detail kept pct 48.29; chart ramp step before 1.00; chart ramp step after 2.59; astronaut change rmse 38.07; astronaut mean luma before 113; astronaut mean luma after 124; astronaut contrast before 75.37; astronaut contrast after 86.47; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.768; astronaut clip low before pct 12.36; astronaut clip low after pct 12.58; coffee change rmse 53.47; coffee mean luma before 98.31; coffee mean luma after 112; coffee contrast before 58.28; coffee contrast after 67.77; coffee saturation before 0.727; coffee saturation after 0.000; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 29.57; chelsea mean luma before 117; chelsea mean luma after 119; chelsea contrast before 32.14; chelsea contrast after 42.92; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 47.20; rocket mean luma before 56.39; rocket mean luma after 24.86; rocket contrast before 32.30; rocket contrast after 37.23; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.022; rocket clip low before pct 0.090; rocket clip low after pct 0.466; speed mp per s 0.287; memory java mb 50.26; memory java change mb 3.49; memory native mb 308; memory native change mb -0.161; screen frames 194; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Highlights are compressed (55% of their detail kept)
- **Remark:** Shadows are compressed (48% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-39_results.png (1109 x 160 px, 198 KB)

#### PRE-CHK-40: Cinematic B&W: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:27
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic B&W: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 50.36; memory java change mb 0.033; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-40: Cinematic B&W: colour on the sample photos

- **Status:** Pass, 3264 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic B&W: 5 of 5 pictures fine (chart: change 37.3, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 462 ms; render astronaut 910 ms; render coffee 597 ms; render chelsea 463 ms; render rocket 596 ms
- **Measured:** chart change rmse 37.27; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.15; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 1.06; chart clip low before pct 0.095; chart clip low after pct 1.36; chart highlight detail kept pct 65.77; chart shadow detail kept pct 50.90; chart ramp step before 1.00; chart ramp step after 3.07; astronaut change rmse 37.24; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.21; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.667; astronaut clip low before pct 12.36; astronaut clip low after pct 12.96; coffee change rmse 53.53; coffee mean luma before 98.31; coffee mean luma after 85.28; coffee contrast before 58.28; coffee contrast after 66.52; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.073; coffee clip low before pct 0; coffee clip low after pct 0.017; chelsea change rmse 31.02; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.35; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.004; rocket change rmse 41.17; rocket mean luma before 56.39; rocket mean luma after 29.55; rocket contrast before 32.30; rocket contrast after 33.94; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.021; rocket clip low before pct 0.090; rocket clip low after pct 0.249; speed mp per s 0.291; memory java mb 34.09; memory java change mb -16.33; memory native mb 308; memory native change mb 0.015; screen frames 191; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-40_results.png (1109 x 160 px, 203 KB)

#### PRE-CHK-41: Cinematic film: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:30
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic film: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 34.19; memory java change mb 0.033; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-41: Cinematic film: colour on the sample photos

- **Status:** Pass, 3253 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:30
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic film: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 121, contrast 74 to 79, saturation 0.18 to 0.35)
- **Timings:** render chart 431 ms; render astronaut 885 ms; render coffee 582 ms; render chelsea 451 ms; render rocket 616 ms
- **Measured:** chart change rmse 21.53; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 78.90; chart saturation before 0.183; chart saturation after 0.348; chart warmth shift -6.25; chart clip high before pct 0.063; chart clip high after pct 0.347; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 78.00; chart shadow detail kept pct 57.99; chart ramp step before 1.00; chart ramp step after 2.43; chart skin hue drift deg 0.603; astronaut change rmse 14.32; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 80.87; astronaut saturation before 0.357; astronaut saturation after 0.422; astronaut warmth shift 10.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0.835; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.00; coffee change rmse 12.19; coffee mean luma before 98.31; coffee mean luma after 97.98; coffee contrast before 58.28; coffee contrast after 63.56; coffee saturation before 0.727; coffee saturation after 0.768; coffee warmth shift 4.66; coffee clip high before pct 0.270; coffee clip high after pct 1.54; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.93; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.04; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.01; rocket change rmse 30.91; rocket mean luma before 56.39; rocket mean luma after 36.06; rocket contrast before 32.30; rocket contrast after 34.28; rocket saturation before 0.623; rocket saturation after 0.867; rocket warmth shift 8.74; rocket clip high before pct 0.298; rocket clip high after pct 0.454; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.21; speed mp per s 0.295; memory java mb 45.35; memory java change mb 11.10; memory native mb 308; memory native change mb -0.002; screen frames 191; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Remark:** Look Teal & orange, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-41_results.png (1109 x 160 px, 341 KB)

#### PRE-CHK-42: HDR 60: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:33
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** HDR 60: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 45.48; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 60 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera can't record HDR (HLG) video, so it records standard video
- **Remark:** This phone adjusts: Super steady stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-42: HDR 60: colour on the sample photos

- **Status:** Pass, 362 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** HDR 60: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 36.00; memory java change mb -9.52; memory native mb 308; memory native change mb -0.024; screen frames 16; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-42_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-43: Vlog walk: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:34
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vlog walk: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3; memory java mb 36.13; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 0.6x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Super steady stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-43: Vlog walk: colour on the sample photos

- **Status:** Pass, 1789 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vlog walk: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 251 ms; render astronaut 449 ms; render coffee 290 ms; render chelsea 224 ms; render rocket 291 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.595; memory java mb 43.80; memory java change mb 7.63; memory native mb 308; memory native change mb 0.006; screen frames 103; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-43_results.png (1109 x 160 px, 331 KB)

#### PRE-CHK-44: Moon: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:36
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Moon: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 43.93; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 10x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-44: Moon: colour on the sample photos

- **Status:** Pass, 351 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Moon: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 38.24; memory java change mb -5.72; memory native mb 308; memory native change mb -0.004; screen frames 16; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-44_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-45: Sport 5x: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:36
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Sport 5x: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 38.34; memory java change mb 0.033; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 5x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-45: Sport 5x: colour on the sample photos

- **Status:** Pass, 327 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Sport 5x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 43.17; memory java change mb 4.77; memory native mb 308; memory native change mb -0.004; screen frames 16; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-45_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-46: Street zone focus: settings work on this phone

- **Status:** Pass, 2 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:36
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Street zone focus: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 43.30; memory java change mb 0.098; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-46: Street zone focus: colour on the sample photos

- **Status:** Pass, 1811 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Street zone focus: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 239 ms; render astronaut 463 ms; render coffee 293 ms; render chelsea 239 ms; render rocket 294 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.579; memory java mb 43.97; memory java change mb 0.631; memory native mb 308; memory native change mb -0.020; screen frames 105; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-46_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-47: Backlit portrait: settings work on this phone

- **Status:** Pass, 5 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:38
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Backlit portrait: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 44.10; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-47: Backlit portrait: colour on the sample photos

- **Status:** Pass, 342 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Backlit portrait: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 45.74; memory java change mb 1.61; memory native mb 308; memory native change mb 0.014; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-47_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-48: Snow & beach: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:38
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Snow & beach: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.87; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-48: Snow & beach: colour on the sample photos

- **Status:** Pass, 350 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Snow & beach: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 35.52; memory java change mb -10.38; memory native mb 308; memory native change mb -0.008; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-48_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-49: Smart photo: settings work on this phone

- **Status:** Pass, 2 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:39
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Smart photo: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 35.65; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-49: Smart photo: colour on the sample photos

- **Status:** Pass, 315 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Smart photo: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 48.03; memory java change mb 12.34; memory native mb 308; memory native change mb -0.043; screen frames 15; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-49_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-50: Night stack: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:39
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night stack: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 48.16; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-50: Night stack: colour on the sample photos

- **Status:** Pass, 338 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night stack: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 39.54; memory java change mb -8.65; memory native mb 308; memory native change mb -0.024; screen frames 17; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-50_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-51: HDR merge: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:40
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** HDR merge: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 39.67; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-51: HDR merge: colour on the sample photos

- **Status:** Pass, 366 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** HDR merge: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 48.38; memory java change mb 8.68; memory native mb 308; memory native change mb 0.016; screen frames 18; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-51_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-52: Original: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:40
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Original; id builtin.original; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Original: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 48.51; memory java change mb 0.066; memory native mb 308; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-52: Original: colour on the sample photos

- **Status:** Pass, 343 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Original; id builtin.original; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Original: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 38.04; memory java change mb -10.51; memory native mb 308; memory native change mb -0.003; screen frames 17; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-52_results.png (1109 x 160 px, 304 KB)

#### PRE-ORIG: Original is first and plain

- **Status:** Pass, 13 ms
- **Area:** Presets
- **Started:** 2026-12-25 14:31:40
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Read the first preset on the ring 2. Check it has no look, filter, retouch or merge
- **Expected:** Original comes first, with the phone's own colours
- **Actual:** Original is first and plain: no look, filter, retouch or merge
- **Measured:** memory java mb 38.17; memory java change mb 0.066; memory native mb 308; memory native change mb 0.055; screen frames 1; screen dropped frames 0; screen longest frame ms 0

### Looks

#### LOOK-01: Look Natural

- **Status:** Pass, 376 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Natural; about The phone's own tone and colour, nothing added
- **Steps:** 1. Apply Natural the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Natural changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Natural: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 42.26; memory java change mb 4.06; memory native mb 308; memory native change mb -0.049; screen frames 17; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** This look is meant to leave the colours as they are
- **Pictures:** images/LOOK-01_results.png (1109 x 160 px, 304 KB)

#### LOOK-02: Look Rich contrast

- **Status:** Pass, 1807 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:41
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Rich contrast; about Deep contrast, dense rich colour, blues and greens with weight; skin stays natural
- **Steps:** 1. Apply Rich contrast the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Rich contrast changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Rich contrast: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 256 ms; render astronaut 443 ms; render coffee 295 ms; render chelsea 226 ms; render rocket 290 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.595; memory java mb 44.08; memory java change mb 1.78; memory native mb 308; memory native change mb -0.056; screen frames 103; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Pictures:** images/LOOK-02_results.png (1109 x 160 px, 326 KB)

#### LOOK-03: Look Bright & airy

- **Status:** Pass, 1848 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:42
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Bright & airy; about Light and airy: lifted midtones, soft cool-clean colour, quiet greens
- **Steps:** 1. Apply Bright & airy the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Bright & airy changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Bright & airy: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 242 ms; render astronaut 460 ms; render coffee 300 ms; render chelsea 252 ms; render rocket 299 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.570; memory java mb 46.49; memory java change mb 2.35; memory native mb 308; memory native change mb 0.022; screen frames 107; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-03_results.png (1109 x 160 px, 331 KB)

#### LOOK-04: Look Warm film

- **Status:** Pass, 3247 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:44
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Warm film; about Warm portrait film: creamy highlights, soft faded blacks, olive greens, fine grain
- **Steps:** 1. Apply Warm film the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Warm film changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Warm film: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 428 ms; render astronaut 876 ms; render coffee 591 ms; render chelsea 451 ms; render rocket 593 ms
- **Measured:** chart change rmse 18.87; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.05; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.91; chart clip high before pct 0.063; chart clip high after pct 0.007; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 85.85; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 14.00; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.78; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 13.85; astronaut clip high before pct 0.861; astronaut clip high after pct 0.320; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.52; coffee change rmse 13.39; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.35; coffee saturation before 0.727; coffee saturation after 0.683; coffee warmth shift 7.32; coffee clip high before pct 0.270; coffee clip high after pct 0.327; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.509; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.63; rocket mean luma before 56.39; rocket mean luma after 66.46; rocket contrast before 32.30; rocket contrast after 30.55; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.70; rocket clip high before pct 0.298; rocket clip high after pct 0.295; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.297; memory java mb 39.54; memory java change mb -7.02; memory native mb 308; memory native change mb 0.003; screen frames 189; screen dropped frames 0; screen longest frame ms 16.67
- **Pictures:** images/LOOK-04_results.png (1109 x 160 px, 345 KB)

#### LOOK-05: Look Cool

- **Status:** Pass, 1906 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:48
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Cool; about Crisp and cool: blue-steel shadows, clean whites, calm warm tones
- **Steps:** 1. Apply Cool the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Cool changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Cool: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 121, contrast 74 to 80, saturation 0.18 to 0.38)
- **Timings:** render chart 239 ms; render astronaut 450 ms; render coffee 324 ms; render chelsea 273 ms; render rocket 328 ms
- **Measured:** chart change rmse 19.85; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 79.88; chart saturation before 0.183; chart saturation after 0.376; chart warmth shift -33.44; chart clip high before pct 0.063; chart clip high after pct 0.248; chart clip low before pct 0.095; chart clip low after pct 0.114; chart highlight detail kept pct 75.13; chart shadow detail kept pct 58.84; chart ramp step before 1.00; chart ramp step after 1.71; chart skin hue drift deg 1.27; astronaut change rmse 14.36; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 82.06; astronaut saturation before 0.357; astronaut saturation after 0.360; astronaut warmth shift -19.40; astronaut clip high before pct 0.861; astronaut clip high after pct 0.738; astronaut clip low before pct 12.36; astronaut clip low after pct 13.00; astronaut skin hue drift deg 1.73; coffee change rmse 14.73; coffee mean luma before 98.31; coffee mean luma after 92.86; coffee contrast before 58.28; coffee contrast after 65.44; coffee saturation before 0.727; coffee saturation after 0.697; coffee warmth shift -21.61; coffee clip high before pct 0.270; coffee clip high after pct 0.446; coffee clip low before pct 0; coffee clip low after pct 0.002; coffee skin hue drift deg 2.10; chelsea change rmse 11.63; chelsea mean luma before 117; chelsea mean luma after 113; chelsea contrast before 32.14; chelsea contrast after 40.73; chelsea saturation before 0.432; chelsea saturation after 0.402; chelsea warmth shift -12.47; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.78; rocket change rmse 23.24; rocket mean luma before 56.39; rocket mean luma after 38.08; rocket contrast before 32.30; rocket contrast after 34.26; rocket saturation before 0.623; rocket saturation after 0.864; rocket warmth shift -8.01; rocket clip high before pct 0.298; rocket clip high after pct 0.056; rocket clip low before pct 0.090; rocket clip low after pct 0.152; rocket skin hue drift deg 3.15; speed mp per s 0.543; memory java mb 51.85; memory java change mb 12.25; memory native mb 308; memory native change mb -0.004; screen frames 111; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (59% of their detail kept)
- **Pictures:** images/LOOK-05_results.png (1109 x 160 px, 331 KB)

#### LOOK-06: Look Matte fade

- **Status:** Pass, 3222 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:49
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Matte fade; about Faded matte film: milky blacks, soft whites, muted earthy colour
- **Steps:** 1. Apply Matte fade the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Matte fade changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Matte fade: 5 of 5 pictures fine (chart: change 23.2, brightness 125 to 129, contrast 74 to 56, saturation 0.18 to 0.22)
- **Timings:** render chart 442 ms; render astronaut 871 ms; render coffee 578 ms; render chelsea 447 ms; render rocket 583 ms
- **Measured:** chart change rmse 23.25; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 55.70; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift -0.410; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 70.00; chart shadow detail kept pct 61.86; chart ramp step before 1.00; chart ramp step after 1.60; chart skin hue drift deg 1.16; astronaut change rmse 22.66; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 55.72; astronaut saturation before 0.357; astronaut saturation after 0.315; astronaut warmth shift -7.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.50; coffee change rmse 20.68; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 43.26; coffee saturation before 0.727; coffee saturation after 0.553; coffee warmth shift -19.02; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.028; chelsea change rmse 9.39; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 24.99; chelsea saturation before 0.432; chelsea saturation after 0.364; chelsea warmth shift -8.82; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.29; rocket change rmse 19.99; rocket mean luma before 56.39; rocket mean luma after 75.53; rocket contrast before 32.30; rocket contrast after 23.40; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift -1.79; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.77; speed mp per s 0.301; memory java mb 49.26; memory java change mb -2.65; memory native mb 308; memory native change mb 0.005; screen frames 186; screen dropped frames 2; screen longest frame ms 33.33
- **Pictures:** images/LOOK-06_results.png (1109 x 160 px, 318 KB)

#### LOOK-07: Look Teal & orange

- **Status:** Pass, 1907 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:53
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Teal & orange; about Cinematic teal shadows and amber highlights, skin kept natural
- **Steps:** 1. Apply Teal & orange the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Teal & orange changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Teal & orange: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 121, contrast 74 to 79, saturation 0.18 to 0.35)
- **Timings:** render chart 236 ms; render astronaut 455 ms; render coffee 299 ms; render chelsea 227 ms; render rocket 402 ms
- **Measured:** chart change rmse 21.52; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 78.88; chart saturation before 0.183; chart saturation after 0.348; chart warmth shift -6.27; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 77.72; chart shadow detail kept pct 57.70; chart ramp step before 1.00; chart ramp step after 1.65; chart skin hue drift deg 0.633; astronaut change rmse 14.29; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 80.87; astronaut saturation before 0.357; astronaut saturation after 0.420; astronaut warmth shift 10.52; astronaut clip high before pct 0.861; astronaut clip high after pct 0.567; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.00; coffee change rmse 12.16; coffee mean luma before 98.31; coffee mean luma after 97.98; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.768; coffee warmth shift 4.72; coffee clip high before pct 0.270; coffee clip high after pct 1.06; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.82; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.01; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.02; rocket change rmse 30.95; rocket mean luma before 56.39; rocket mean luma after 36.03; rocket contrast before 32.30; rocket contrast after 34.29; rocket saturation before 0.623; rocket saturation after 0.872; rocket warmth shift 8.55; rocket clip high before pct 0.298; rocket clip high after pct 0.469; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.19; speed mp per s 0.540; memory java mb 36.18; memory java change mb -13.15; memory native mb 308; memory native change mb -0.016; screen frames 110; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Pictures:** images/LOOK-07_results.png (1109 x 160 px, 323 KB)

#### LOOK-08: Look Night tungsten

- **Status:** Pass, 1805 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Night tungsten; about Night city: deep blue shadows, glowing warm lights, rich neon
- **Steps:** 1. Apply Night tungsten the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Night tungsten changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Night tungsten: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 242 ms; render astronaut 460 ms; render coffee 298 ms; render chelsea 225 ms; render rocket 303 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 77.99; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.54; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.79; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.11; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.51; astronaut clip high before pct 0.861; astronaut clip high after pct 0.003; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.09; coffee mean luma before 98.31; coffee mean luma after 84.17; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.21; coffee clip high before pct 0.270; coffee clip high after pct 0.036; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.960; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.46; rocket contrast before 32.30; rocket contrast after 31.94; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.49; rocket clip high before pct 0.298; rocket clip high after pct 0.310; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.581; memory java mb 43.97; memory java change mb 7.73; memory native mb 308; memory native change mb 0.023; screen frames 104; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Pictures:** images/LOOK-08_results.png (1109 x 160 px, 324 KB)

#### LOOK-09: Look Golden hour

- **Status:** Pass, 1825 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:56
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Golden hour; about Golden hour: warm low sun, amber highlights, warm greens, no orange skin
- **Steps:** 1. Apply Golden hour the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Golden hour changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Golden hour: 5 of 5 pictures fine (chart: change 24.0, brightness 125 to 134, contrast 74 to 74, saturation 0.18 to 0.36)
- **Timings:** render chart 247 ms; render astronaut 464 ms; render coffee 300 ms; render chelsea 226 ms; render rocket 298 ms
- **Measured:** chart change rmse 24.01; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 74.48; chart saturation before 0.183; chart saturation after 0.362; chart warmth shift 39.17; chart clip high before pct 0.063; chart clip high after pct 5.48; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 86.95; chart shadow detail kept pct 98.76; chart ramp step before 1.00; chart ramp step after 1.51; chart skin hue drift deg 0.924; astronaut change rmse 17.27; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 79.09; astronaut saturation before 0.357; astronaut saturation after 0.431; astronaut warmth shift 23.81; astronaut clip high before pct 0.861; astronaut clip high after pct 3.94; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.09; coffee change rmse 18.71; coffee mean luma before 98.31; coffee mean luma after 114; coffee contrast before 58.28; coffee contrast after 61.31; coffee saturation before 0.727; coffee saturation after 0.753; coffee warmth shift 24.58; coffee clip high before pct 0.270; coffee clip high after pct 3.86; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.145; chelsea change rmse 20.89; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 35.31; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 16.47; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.33; rocket change rmse 12.30; rocket mean luma before 56.39; rocket mean luma after 63.51; rocket contrast before 32.30; rocket contrast after 34.58; rocket saturation before 0.623; rocket saturation after 0.429; rocket warmth shift 22.64; rocket clip high before pct 0.298; rocket clip high after pct 0.663; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.336; speed mp per s 0.580; memory java mb 38.42; memory java change mb -5.62; memory native mb 308; memory native change mb 0.004; screen frames 105; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** 3.1% more of the picture reaches full brightness in one colour channel
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-09_results.png (1109 x 160 px, 328 KB)

#### LOOK-10: Look Flat

- **Status:** Pass, 1864 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:31:58
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Flat; about Flat base: low contrast and colour for grading later (Lumora's own curve, not a camera Log profile)
- **Steps:** 1. Apply Flat the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Flat changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Flat: 5 of 5 pictures fine (chart: change 22.2, brightness 125 to 125, contrast 74 to 53, saturation 0.18 to 0.14)
- **Timings:** render chart 262 ms; render astronaut 444 ms; render coffee 314 ms; render chelsea 258 ms; render rocket 294 ms
- **Measured:** chart change rmse 22.22; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 52.90; chart saturation before 0.183; chart saturation after 0.136; chart warmth shift -3.32; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.63; chart shadow detail kept pct 80.21; chart ramp step before 1.00; chart ramp step after 0.966; chart skin hue drift deg 0.239; astronaut change rmse 23.68; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 53.84; astronaut saturation before 0.357; astronaut saturation after 0.240; astronaut warmth shift -12.73; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.104; coffee change rmse 24.20; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 41.19; coffee saturation before 0.727; coffee saturation after 0.515; coffee warmth shift -30.31; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.429; chelsea change rmse 12.97; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 22.57; chelsea saturation before 0.432; chelsea saturation after 0.315; chelsea warmth shift -16.98; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.281; rocket change rmse 21.92; rocket mean luma before 56.39; rocket mean luma after 76.44; rocket contrast before 32.30; rocket contrast after 23.51; rocket saturation before 0.623; rocket saturation after 0.409; rocket warmth shift 7.54; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.175; speed mp per s 0.570; memory java mb 43.20; memory java change mb 4.71; memory native mb 308; memory native change mb 0.001; screen frames 104; screen dropped frames 3; screen longest frame ms 66.67
- **Pictures:** images/LOOK-10_results.png (1109 x 160 px, 292 KB)

#### LOOK-11: Look Fresh food

- **Status:** Pass, 1825 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:00
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Fresh food; about Appetising: warm, juicy reds, oranges and greens, clean contrast
- **Steps:** 1. Apply Fresh food the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Fresh food changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Fresh food: 5 of 5 pictures fine (chart: change 20.1, brightness 125 to 134, contrast 74 to 79, saturation 0.18 to 0.30)
- **Timings:** render chart 257 ms; render astronaut 451 ms; render coffee 301 ms; render chelsea 227 ms; render rocket 292 ms
- **Measured:** chart change rmse 20.15; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 79.28; chart saturation before 0.183; chart saturation after 0.303; chart warmth shift 21.74; chart clip high before pct 0.063; chart clip high after pct 5.96; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 66.48; chart shadow detail kept pct 87.03; chart ramp step before 1.00; chart ramp step after 1.70; chart skin hue drift deg 1.15; astronaut change rmse 17.25; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.94; astronaut saturation before 0.357; astronaut saturation after 0.407; astronaut warmth shift 15.20; astronaut clip high before pct 0.861; astronaut clip high after pct 6.84; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 1.05; coffee change rmse 20.15; coffee mean luma before 98.31; coffee mean luma after 115; coffee contrast before 58.28; coffee contrast after 64.39; coffee saturation before 0.727; coffee saturation after 0.762; coffee warmth shift 23.67; coffee clip high before pct 0.270; coffee clip high after pct 7.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.567; chelsea change rmse 23.95; chelsea mean luma before 117; chelsea mean luma after 140; chelsea contrast before 32.14; chelsea contrast after 37.77; chelsea saturation before 0.432; chelsea saturation after 0.453; chelsea warmth shift 16.13; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.30; rocket change rmse 8.55; rocket mean luma before 56.39; rocket mean luma after 56.68; rocket contrast before 32.30; rocket contrast after 38.04; rocket saturation before 0.623; rocket saturation after 0.680; rocket warmth shift -3.12; rocket clip high before pct 0.298; rocket clip high after pct 0.836; rocket clip low before pct 0.090; rocket clip low after pct 0.074; rocket skin hue drift deg 0.169; speed mp per s 0.587; memory java mb 44.04; memory java change mb 0.811; memory native mb 308; memory native change mb -0.014; screen frames 105; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 6.0% more of the picture reaches full brightness in one colour channel
- **Remark:** 7.4% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-11_results.png (1109 x 160 px, 334 KB)

#### LOOK-12: Look Soft pastel

- **Status:** Pass, 1808 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:02
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Soft pastel; about Soft pastel: airy lifted tones, minty greens, gentle pink highlights
- **Steps:** 1. Apply Soft pastel the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Soft pastel changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Soft pastel: 5 of 5 pictures fine (chart: change 31.0, brightness 125 to 146, contrast 74 to 68, saturation 0.18 to 0.18)
- **Timings:** render chart 239 ms; render astronaut 448 ms; render coffee 291 ms; render chelsea 243 ms; render rocket 300 ms
- **Measured:** chart change rmse 31.00; chart mean luma before 125; chart mean luma after 146; chart contrast before 73.52; chart contrast after 67.60; chart saturation before 0.183; chart saturation after 0.176; chart warmth shift -1.76; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.72; chart shadow detail kept pct 79.44; chart ramp step before 1.00; chart ramp step after 1.77; chart skin hue drift deg 2.07; astronaut change rmse 26.00; astronaut mean luma before 113; astronaut mean luma after 136; astronaut contrast before 75.37; astronaut contrast after 70.77; astronaut saturation before 0.357; astronaut saturation after 0.283; astronaut warmth shift -3.32; astronaut clip high before pct 0.861; astronaut clip high after pct 0.014; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.18; coffee change rmse 32.04; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 55.18; coffee saturation before 0.727; coffee saturation after 0.519; coffee warmth shift -14.88; coffee clip high before pct 0.270; coffee clip high after pct 0.242; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 2.23; chelsea change rmse 29.72; chelsea mean luma before 117; chelsea mean luma after 146; chelsea contrast before 32.14; chelsea contrast after 31.05; chelsea saturation before 0.432; chelsea saturation after 0.328; chelsea warmth shift -4.48; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.02; rocket change rmse 33.11; rocket mean luma before 56.39; rocket mean luma after 89.48; rocket contrast before 32.30; rocket contrast after 31.38; rocket saturation before 0.623; rocket saturation after 0.447; rocket warmth shift -2.39; rocket clip high before pct 0.298; rocket clip high after pct 0.406; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 4.45; speed mp per s 0.582; memory java mb 45.81; memory java change mb 1.70; memory native mb 308; memory native change mb 0.021; screen frames 103; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Highlights are compressed (50% of their detail kept)
- **Pictures:** images/LOOK-12_results.png (1109 x 160 px, 321 KB)

#### LOOK-13: Look Tungsten cinema

- **Status:** Pass, 3232 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:04
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Tungsten cinema; about Cinema tungsten: cool blue balance, warm highlights, lifted blacks, grain
- **Steps:** 1. Apply Tungsten cinema the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Tungsten cinema changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Tungsten cinema: 5 of 5 pictures fine (chart: change 20.6, brightness 125 to 120, contrast 74 to 70, saturation 0.18 to 0.45)
- **Timings:** render chart 415 ms; render astronaut 893 ms; render coffee 595 ms; render chelsea 447 ms; render rocket 581 ms
- **Measured:** chart change rmse 20.64; chart mean luma before 125; chart mean luma after 120; chart contrast before 73.52; chart contrast after 70.00; chart saturation before 0.183; chart saturation after 0.448; chart warmth shift -28.74; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.87; chart shadow detail kept pct 59.05; chart ramp step before 1.00; chart ramp step after 2.70; chart skin hue drift deg 0.913; astronaut change rmse 13.06; astronaut mean luma before 113; astronaut mean luma after 112; astronaut contrast before 75.37; astronaut contrast after 70.72; astronaut saturation before 0.357; astronaut saturation after 0.411; astronaut warmth shift -10.21; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.18; coffee change rmse 12.38; coffee mean luma before 98.31; coffee mean luma after 92.88; coffee contrast before 58.28; coffee contrast after 57.00; coffee saturation before 0.727; coffee saturation after 0.670; coffee warmth shift -11.91; coffee clip high before pct 0.270; coffee clip high after pct 0.020; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 2.20; chelsea change rmse 8.32; chelsea mean luma before 117; chelsea mean luma after 112; chelsea contrast before 32.14; chelsea contrast after 34.41; chelsea saturation before 0.432; chelsea saturation after 0.400; chelsea warmth shift -9.27; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.48; rocket change rmse 20.35; rocket mean luma before 56.39; rocket mean luma after 47.45; rocket contrast before 32.30; rocket contrast after 28.88; rocket saturation before 0.623; rocket saturation after 0.889; rocket warmth shift -20.37; rocket clip high before pct 0.298; rocket clip high after pct 0.221; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.70; speed mp per s 0.297; memory java mb 36.15; memory java change mb -9.72; memory native mb 308; memory native change mb 0.004; screen frames 189; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (59% of their detail kept)
- **Pictures:** images/LOOK-13_results.png (1109 x 160 px, 352 KB)

#### LOOK-14: Look Bleach bypass

- **Status:** Pass, 3203 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:07
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Bleach bypass; about Bleach bypass: hard contrast, silvery desaturated colour, grain
- **Steps:** 1. Apply Bleach bypass the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Bleach bypass changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Bleach bypass: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 120, contrast 74 to 81, saturation 0.18 to 0.15)
- **Timings:** render chart 425 ms; render astronaut 870 ms; render coffee 584 ms; render chelsea 448 ms; render rocket 591 ms
- **Measured:** chart change rmse 21.49; chart mean luma before 125; chart mean luma after 120; chart contrast before 73.52; chart contrast after 81.39; chart saturation before 0.183; chart saturation after 0.153; chart warmth shift -5.07; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.631; chart highlight detail kept pct 60.80; chart shadow detail kept pct 48.10; chart ramp step before 1.00; chart ramp step after 2.55; chart skin hue drift deg 1.10; astronaut change rmse 16.85; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 82.15; astronaut saturation before 0.357; astronaut saturation after 0.287; astronaut warmth shift -15.98; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 13.22; astronaut skin hue drift deg 2.55; coffee change rmse 21.31; coffee mean luma before 98.31; coffee mean luma after 94.45; coffee contrast before 58.28; coffee contrast after 64.76; coffee saturation before 0.727; coffee saturation after 0.605; coffee warmth shift -39.59; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0.008; coffee skin hue drift deg 0.356; chelsea change rmse 15.87; chelsea mean luma before 117; chelsea mean luma after 109; chelsea contrast before 32.14; chelsea contrast after 41.43; chelsea saturation before 0.432; chelsea saturation after 0.348; chelsea warmth shift -21.25; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.710; rocket change rmse 26.07; rocket mean luma before 56.39; rocket mean luma after 36.82; rocket contrast before 32.30; rocket contrast after 34.04; rocket saturation before 0.623; rocket saturation after 0.607; rocket warmth shift 18.82; rocket clip high before pct 0.298; rocket clip high after pct 0.019; rocket clip low before pct 0.090; rocket clip low after pct 0.180; rocket skin hue drift deg 0.468; speed mp per s 0.299; memory java mb 51.41; memory java change mb 15.19; memory native mb 308; memory native change mb 0.006; screen frames 185; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Shadows are compressed (48% of their detail kept)
- **Pictures:** images/LOOK-14_results.png (1109 x 160 px, 338 KB)

#### LOOK-15: Look Mono red filter

- **Status:** Warning, 3197 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Mono red filter; about Black and white through a red filter: dark skies, bright skin, grain
- **Steps:** 1. Apply Mono red filter the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Mono red filter changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Mono red filter: 4 of 5 pictures fine (chart: change 37.6, brightness 125 to 125, contrast 74 to 85, saturation 0.18 to 0.00)
- **Timings:** render chart 453 ms; render astronaut 918 ms; render coffee 601 ms; render chelsea 470 ms; render rocket 617 ms
- **Measured:** chart change rmse 37.56; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 84.53; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.994; chart clip low before pct 0.095; chart clip low after pct 0.711; chart highlight detail kept pct 67.57; chart shadow detail kept pct 54.30; chart ramp step before 1.00; chart ramp step after 3.17; astronaut change rmse 52.13; astronaut mean luma before 113; astronaut mean luma after 140; astronaut contrast before 75.37; astronaut contrast after 88.30; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.758; astronaut clip low before pct 12.36; astronaut clip low after pct 12.33; coffee change rmse 77.04; coffee mean luma before 98.31; coffee mean luma after 150; coffee contrast before 58.28; coffee contrast after 70.75; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 41.45; chelsea mean luma before 117; chelsea mean luma after 144; chelsea contrast before 32.14; chelsea contrast after 41.71; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.003; rocket change rmse 41.52; rocket mean luma before 56.39; rocket mean luma after 33.14; rocket contrast before 32.30; rocket contrast after 40.53; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.038; rocket clip low before pct 0.090; rocket clip low after pct 0.333; speed mp per s 0.287; memory java mb 49.06; memory java change mb -2.41; memory native mb 308; memory native change mb 0.004; screen frames 189; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** coffee: Brightness jumps by 51 levels
- **Remark:** Shadows are compressed (54% of their detail kept)
- **Remark:** Black and white result: skin hue not checked
- **Pictures:** images/LOOK-15_results.png (1109 x 160 px, 202 KB)

#### LOOK-16: Look Toned mono

- **Status:** Pass, 3253 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:13
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Toned mono; about Soft black and white with warm sepia-toned shadows and grain
- **Steps:** 1. Apply Toned mono the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Toned mono changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Toned mono: 5 of 5 pictures fine (chart: change 32.3, brightness 125 to 129, contrast 74 to 70, saturation 0.18 to 0.13)
- **Timings:** render chart 448 ms; render astronaut 924 ms; render coffee 619 ms; render chelsea 471 ms; render rocket 630 ms
- **Measured:** chart change rmse 32.26; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 69.75; chart saturation before 0.183; chart saturation after 0.131; chart warmth shift -4.68; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 82.28; chart shadow detail kept pct 73.18; chart ramp step before 1.00; chart ramp step after 2.20; astronaut change rmse 33.01; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 69.70; astronaut saturation before 0.357; astronaut saturation after 0.191; astronaut warmth shift -38.61; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; coffee change rmse 48.86; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 53.25; coffee saturation before 0.727; coffee saturation after 0.127; coffee warmth shift -101; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 26.26; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 31.76; chelsea saturation before 0.432; chelsea saturation after 0.044; chelsea warmth shift -57.58; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 29.16; rocket mean luma before 56.39; rocket mean luma after 61.90; rocket contrast before 32.30; rocket contrast after 29.34; rocket saturation before 0.623; rocket saturation after 0.260; rocket warmth shift 53.95; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; speed mp per s 0.282; memory java mb 43.32; memory java change mb -5.80; memory native mb 308; memory native change mb -0.016; screen frames 190; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Black and white result: skin hue not checked
- **Pictures:** images/LOOK-16_results.png (1109 x 160 px, 275 KB)

#### LOOK-17: Look Vivid pop

- **Status:** Pass, 1804 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:17
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Vivid pop; about Vivid and bright: open shadows, saturated blues and greens, skin kept natural
- **Steps:** 1. Apply Vivid pop the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Vivid pop changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Vivid pop: 5 of 5 pictures fine (chart: change 21.4, brightness 125 to 136, contrast 74 to 77, saturation 0.18 to 0.31)
- **Timings:** render chart 243 ms; render astronaut 442 ms; render coffee 293 ms; render chelsea 226 ms; render rocket 314 ms
- **Measured:** chart change rmse 21.44; chart mean luma before 125; chart mean luma after 136; chart contrast before 73.52; chart contrast after 77.32; chart saturation before 0.183; chart saturation after 0.310; chart warmth shift -6.67; chart clip high before pct 0.063; chart clip high after pct 5.37; chart clip low before pct 0.095; chart clip low after pct 0.088; chart highlight detail kept pct 63.90; chart shadow detail kept pct 110; chart ramp step before 1.00; chart ramp step after 1.50; chart skin hue drift deg 0.020; astronaut change rmse 18.34; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.84; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 5.63; astronaut clip high before pct 0.861; astronaut clip high after pct 3.86; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 0.900; coffee change rmse 16.92; coffee mean luma before 98.31; coffee mean luma after 110; coffee contrast before 58.28; coffee contrast after 63.39; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift 22.93; coffee clip high before pct 0.270; coffee clip high after pct 1.76; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.604; chelsea change rmse 20.82; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 36.85; chelsea saturation before 0.432; chelsea saturation after 0.449; chelsea warmth shift 13.49; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.803; rocket change rmse 18.28; rocket mean luma before 56.39; rocket mean luma after 55.48; rocket contrast before 32.30; rocket contrast after 36.98; rocket saturation before 0.623; rocket saturation after 0.837; rocket warmth shift -26.68; rocket clip high before pct 0.298; rocket clip high after pct 0.530; rocket clip low before pct 0.090; rocket clip low after pct 0.079; rocket skin hue drift deg 1.04; speed mp per s 0.586; memory java mb 36.04; memory java change mb -7.35; memory native mb 308; memory native change mb 0.022; screen frames 103; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** 3.0% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-17_results.png (1109 x 160 px, 334 KB)

#### LOOK-18: Look True tone

- **Status:** Pass, 1805 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look True tone; about Warm, rich colour with real contrast, like a classic colour negative
- **Steps:** 1. Apply True tone the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** True tone changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** True tone: 5 of 5 pictures fine (chart: change 20.2, brightness 125 to 121, contrast 74 to 82, saturation 0.18 to 0.33)
- **Timings:** render chart 243 ms; render astronaut 453 ms; render coffee 296 ms; render chelsea 231 ms; render rocket 292 ms
- **Measured:** chart change rmse 20.16; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 82.35; chart saturation before 0.183; chart saturation after 0.327; chart warmth shift 23.93; chart clip high before pct 0.063; chart clip high after pct 2.06; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 74.35; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.67; chart skin hue drift deg 0.576; astronaut change rmse 15.60; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 83.84; astronaut saturation before 0.357; astronaut saturation after 0.438; astronaut warmth shift 14.29; astronaut clip high before pct 0.861; astronaut clip high after pct 1.72; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.21; coffee change rmse 14.52; coffee mean luma before 98.31; coffee mean luma after 95.01; coffee contrast before 58.28; coffee contrast after 65.63; coffee saturation before 0.727; coffee saturation after 0.816; coffee warmth shift 10.88; coffee clip high before pct 0.270; coffee clip high after pct 1.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.472; chelsea change rmse 13.08; chelsea mean luma before 117; chelsea mean luma after 114; chelsea contrast before 32.14; chelsea contrast after 42.46; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 12.78; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.955; rocket change rmse 26.25; rocket mean luma before 56.39; rocket mean luma after 35.46; rocket contrast before 32.30; rocket contrast after 34.87; rocket saturation before 0.623; rocket saturation after 0.806; rocket warmth shift 9.34; rocket clip high before pct 0.298; rocket clip high after pct 0.573; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.095; speed mp per s 0.587; memory java mb 48.23; memory java change mb 12.12; memory native mb 308; memory native change mb 0.005; screen frames 105; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Pictures:** images/LOOK-18_results.png (1109 x 160 px, 329 KB)

#### LOOK-19: Look Soft glow

- **Status:** Pass, 1816 ms
- **Area:** Looks
- **Started:** 2026-12-25 14:32:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Soft glow; about Flattering for faces: soft low contrast, warm rosy glow, gentle colour
- **Steps:** 1. Apply Soft glow the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Soft glow changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Soft glow: 5 of 5 pictures fine (chart: change 21.6, brightness 125 to 139, contrast 74 to 71, saturation 0.18 to 0.22)
- **Timings:** render chart 244 ms; render astronaut 448 ms; render coffee 309 ms; render chelsea 225 ms; render rocket 292 ms
- **Measured:** chart change rmse 21.59; chart mean luma before 125; chart mean luma after 139; chart contrast before 73.52; chart contrast after 70.90; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift 17.50; chart clip high before pct 0.063; chart clip high after pct 0.353; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 66.70; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.648; astronaut change rmse 21.28; astronaut mean luma before 113; astronaut mean luma after 132; astronaut contrast before 75.37; astronaut contrast after 75.24; astronaut saturation before 0.357; astronaut saturation after 0.333; astronaut warmth shift 11.25; astronaut clip high before pct 0.861; astronaut clip high after pct 4.46; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.361; coffee change rmse 27.11; coffee mean luma before 98.31; coffee mean luma after 124; coffee contrast before 58.28; coffee contrast after 56.65; coffee saturation before 0.727; coffee saturation after 0.642; coffee warmth shift 10.44; coffee clip high before pct 0.270; coffee clip high after pct 4.42; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.41; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.29; rocket mean luma before 56.39; rocket mean luma after 70.73; rocket contrast before 32.30; rocket contrast after 34.14; rocket saturation before 0.623; rocket saturation after 0.507; rocket warmth shift 6.67; rocket clip high before pct 0.298; rocket clip high after pct 0.646; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.136; speed mp per s 0.586; memory java mb 36.20; memory java change mb -12.10; memory native mb 308; memory native change mb -0.018; screen frames 103; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.1% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-19_results.png (1109 x 160 px, 326 KB)

### Editor sliders

#### DEV-001: Light > Exposure

- **Status:** Pass, 8379 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:22
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Exposure; range -5 to 5 EV; default 0; values tried -5, 2.5, 5
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Exposure to -5, then 2.5, then 5 EV 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter overall; no banding, clipping or skin shift at half strength
- **Actual:** Exposure works: brighter overall, 20.21 at the low end to 220.10 at the high end
- **Timings:** render default 7519 ms; render low 155 ms; render mid 139 ms; render high 129 ms
- **Measured:** measure low 20.21; measure mid 190; measure high 220; rmse low vs source 119; rmse high vs source 109; mean luma source 125; mean luma mid 190; clip high mid pct 50.01; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.28; skin hue drift mid deg 1.11; gpu vs reference psnr db 95.56; memory java mb 51.73; memory java change mb 15.46; memory native mb 313; memory native change mb 4.86; screen frames 474; screen dropped frames 4; screen longest frame ms 50.00
- **Remark:** At the high end 73% of the picture is clipped white
- **Remark:** Tried at -5, 2.50 and 5
- **Pictures:** images/DEV-001_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-002: Light > Contrast

- **Status:** Pass, 959 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:30
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Contrast; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Contrast to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more contrast; no banding, clipping or skin shift at half strength
- **Actual:** Contrast works: more contrast, 40.49 at the low end to 89.45 at the high end
- **Timings:** render default 208 ms; render low 138 ms; render mid 132 ms; render high 129 ms
- **Measured:** measure low 40.49; measure mid 81.38; measure high 89.45; rmse low vs source 33.20; rmse high vs source 19.65; mean luma source 125; mean luma mid 127; clip high mid pct 1.55; clip low mid pct 1.47; ramp step source 1.00; ramp step mid 1.69; skin hue drift mid deg 0.080; gpu vs reference psnr db 103; memory java mb 50.63; memory java change mb -1.13; memory native mb 313; memory native change mb 0.003; screen frames 35; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-002_low_mid_high.png (647 x 160 px, 82 KB)

#### DEV-003: Light > Highlights

- **Status:** Pass, 1089 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:31
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Highlights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights works: brighter in its tones, 167.31 at the low end to 239.44 at the high end
- **Timings:** render default 216 ms; render low 137 ms; render mid 140 ms; render high 125 ms
- **Measured:** measure low 167; measure mid 232; measure high 239; rmse low vs source 27.70; rmse high vs source 14.49; mean luma source 125; mean luma mid 130; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.62; skin hue drift mid deg 0.112; gpu vs reference psnr db 98.57; memory java mb 32.33; memory java change mb -18.30; memory native mb 313; memory native change mb 0.009; screen frames 37; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-003_low_mid_high.png (647 x 160 px, 67 KB)

#### DEV-004: Light > Shadows

- **Status:** Pass, 986 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:32
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Shadows; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows works: brighter in its tones, 22.65 at the low end to 65.97 at the high end
- **Timings:** render default 201 ms; render low 128 ms; render mid 155 ms; render high 140 ms
- **Measured:** measure low 22.65; measure mid 47.62; measure high 65.97; rmse low vs source 7.80; rmse high vs source 20.24; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.002; gpu vs reference psnr db 96.35; memory java mb 59.46; memory java change mb 27.12; memory native mb 313; memory native change mb 0.015; screen frames 37; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-004_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-005: Light > Whites

- **Status:** Pass, 967 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:33
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Whites; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Whites to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Whites works: brighter in its tones, 184.67 at the low end to 246.07 at the high end
- **Timings:** render default 223 ms; render low 143 ms; render mid 130 ms; render high 127 ms
- **Measured:** measure low 185; measure mid 241; measure high 246; rmse low vs source 21.06; rmse high vs source 11.55; mean luma source 125; mean luma mid 129; clip high mid pct 5.05; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.62; skin hue drift mid deg 0.021; gpu vs reference psnr db 95.56; memory java mb 49.89; memory java change mb -9.57; memory native mb 313; memory native change mb -0.014; screen frames 38; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-005_low_mid_high.png (647 x 160 px, 53 KB)

#### DEV-006: Light > Blacks

- **Status:** Pass, 933 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:34
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Blacks; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blacks to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Blacks works: brighter in its tones, 15.83 at the low end to 48.07 at the high end
- **Timings:** render default 207 ms; render low 148 ms; render mid 137 ms; render high 142 ms
- **Measured:** measure low 15.83; measure mid 38.54; measure high 48.07; rmse low vs source 7.68; rmse high vs source 10.12; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0; ramp step source 1.00; ramp step mid 1.10; skin hue drift mid deg 0.001; gpu vs reference psnr db 98.57; memory java mb 64.08; memory java change mb 14.16; memory native mb 313; memory native change mb 0.003; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-006_low_mid_high.png (647 x 160 px, 40 KB)

#### DEV-007: Light > Highlights

- **Status:** Pass, 1017 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:35
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Highlights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights works: brighter in its tones, 199.40 at the low end to 247.04 at the high end
- **Timings:** render default 204 ms; render low 152 ms; render mid 152 ms; render high 129 ms
- **Measured:** measure low 199; measure mid 237; measure high 247; rmse low vs source 15.20; rmse high vs source 14.56; mean luma source 125; mean luma mid 129; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.79; skin hue drift mid deg 0.741; gpu vs reference psnr db 99; memory java mb 40.51; memory java change mb -23.57; memory native mb 313; memory native change mb 0.003; screen frames 37; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-007_low_mid_high.png (647 x 160 px, 41 KB)

#### DEV-008: Light > Lights

- **Status:** Pass, 1008 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:36
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Lights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Lights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Lights works: brighter in its tones, 121.11 at the low end to 181.89 at the high end
- **Timings:** render default 198 ms; render low 145 ms; render mid 155 ms; render high 131 ms
- **Measured:** measure low 121; measure mid 166; measure high 182; rmse low vs source 16.12; rmse high vs source 16.98; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.86; skin hue drift mid deg 0.458; gpu vs reference psnr db 103; memory java mb 40.52; memory java change mb -0.025; memory native mb 313; memory native change mb 0.003; screen frames 37; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-008_low_mid_high.png (647 x 160 px, 68 KB)

#### DEV-009: Light > Darks

- **Status:** Pass, 1032 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:37
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Darks; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Darks to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Darks works: brighter in its tones, 72.70 at the low end to 135.61 at the high end
- **Timings:** render default 209 ms; render low 138 ms; render mid 170 ms; render high 135 ms
- **Measured:** measure low 72.70; measure mid 119; measure high 136; rmse low vs source 19.79; rmse high vs source 20.53; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.90; skin hue drift mid deg 0.394; gpu vs reference psnr db 103; memory java mb 40.52; memory java change mb -0.033; memory native mb 313; memory native change mb 0.003; screen frames 38; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-009_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-010: Light > Shadows

- **Status:** Pass, 976 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:38
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Shadows; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows works: brighter in its tones, 4.42 at the low end to 57.08 at the high end
- **Timings:** render default 193 ms; render low 132 ms; render mid 149 ms; render high 133 ms
- **Measured:** measure low 4.42; measure mid 43.44; measure high 57.08; rmse low vs source 16.18; rmse high vs source 16.76; mean luma source 125; mean luma mid 129; clip high mid pct 0.063; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 1.66; skin hue drift mid deg 2.28; gpu vs reference psnr db 103; memory java mb 48.08; memory java change mb 7.53; memory native mb 313; memory native change mb 0.003; screen frames 36; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-010_low_mid_high.png (647 x 160 px, 51 KB)

#### DEV-011: Light > Shadows split

- **Status:** Pass, 990 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Shadows split; range 10 to 40; default 25; values tried 10, 32.5, 40; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Shadows split to 10, then 32.5, then 40 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows split changed the chart (change 4.18)
- **Timings:** render default 203 ms; render low 138 ms; render mid 130 ms; render high 143 ms
- **Measured:** measure low 4.18; measure mid 1.64; measure high 3.53; rmse low vs source 4.18; rmse high vs source 3.53; mean luma source 124; mean luma mid 124; clip high mid pct 4.93; clip low mid pct 5.03; ramp step source 2; ramp step mid 2.10; gpu vs reference psnr db 95.56; memory java mb 47.67; memory java change mb -0.438; memory native mb 313; memory native change mb 0.003; screen frames 37; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 10, 32.50 and 40
- **Pictures:** images/DEV-011_low_mid_high.png (647 x 160 px, 87 KB)

#### DEV-012: Light > Midtones split

- **Status:** Pass, 1047 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Midtones split; range 35 to 65; default 50; values tried 35, 57.5, 65; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Midtones split to 35, then 57.5, then 65 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones split changed the chart (change 8.96)
- **Timings:** render default 241 ms; render low 142 ms; render mid 138 ms; render high 157 ms
- **Measured:** measure low 8.96; measure mid 5.32; measure high 7.72; rmse low vs source 8.96; rmse high vs source 7.72; mean luma source 124; mean luma mid 121; clip high mid pct 4.93; clip low mid pct 5.07; ramp step source 2; ramp step mid 2; gpu vs reference psnr db 92.55; memory java mb 40.53; memory java change mb -7.18; memory native mb 313; memory native change mb 0.004; screen frames 39; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at 35, 57.50 and 65
- **Pictures:** images/DEV-012_low_mid_high.png (647 x 160 px, 79 KB)

#### DEV-013: Light > Highlights split

- **Status:** Pass, 981 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:41
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Highlights split; range 60 to 90; default 75; values tried 60, 82.5, 90; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Highlights split to 60, then 82.5, then 90 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights split changed the chart (change 3.77)
- **Timings:** render default 207 ms; render low 138 ms; render mid 140 ms; render high 132 ms
- **Measured:** measure low 2.80; measure mid 1.98; measure high 3.77; rmse low vs source 2.80; rmse high vs source 3.77; mean luma source 124; mean luma mid 123; clip high mid pct 5.03; clip low mid pct 5.07; ramp step source 2; ramp step mid 1.79; gpu vs reference psnr db 94.89; memory java mb 32.37; memory java change mb -8.19; memory native mb 313; memory native change mb -0.001; screen frames 36; screen dropped frames 3; screen longest frame ms 33.33
- **Remark:** Tried at 60, 82.50 and 90
- **Pictures:** images/DEV-013_low_mid_high.png (647 x 160 px, 83 KB)

#### DEV-014: Colour > Temp

- **Status:** Pass, 961 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:42
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Temp; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Temp to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets warmer (more red than blue); no banding, clipping or skin shift at half strength
- **Actual:** Temp works: warmer (more red than blue), -39.77 at the low end to 48.84 at the high end
- **Timings:** render default 206 ms; render low 139 ms; render mid 131 ms; render high 144 ms
- **Measured:** measure low -39.77; measure mid 23.78; measure high 48.84; rmse low vs source 23.85; rmse high vs source 18.96; mean luma source 125; mean luma mid 125; clip high mid pct 5.07; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.20; gpu vs reference psnr db 98.57; memory java mb 50.82; memory java change mb 18.46; memory native mb 313; memory native change mb -0.002; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-014_low_mid_high.png (647 x 160 px, 99 KB)

#### DEV-015: Colour > Tint

- **Status:** Pass, 924 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:43
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Tint; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Tint to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more magenta, less green; no banding, clipping or skin shift at half strength
- **Actual:** Tint works: more magenta, less green, -20.55 at the low end to 7.78 at the high end
- **Timings:** render default 207 ms; render low 132 ms; render mid 127 ms; render high 130 ms
- **Measured:** measure low -20.55; measure mid -1.22; measure high 7.78; rmse low vs source 11.55; rmse high vs source 9.81; mean luma source 125; mean luma mid 125; clip high mid pct 4.98; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.25; gpu vs reference psnr db 97.32; memory java mb 50.59; memory java change mb -0.229; memory native mb 313; memory native change mb 0.003; screen frames 34; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-015_low_mid_high.png (647 x 160 px, 96 KB)

#### DEV-016: Colour > Amount

- **Status:** Pass, 887 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:44
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Amount; range 0 to 200%; default 100; values tried 0, 150, 200
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Amount to 0, then 150, then 200% 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on; no banding, clipping or skin shift at half strength
- **Actual:** Amount made no change on the chart, which has nothing for it to work on
- **Timings:** render default 211 ms; render low 128 ms; render mid 126 ms; render high 127 ms
- **Measured:** measure low 0; measure mid 0; measure high 0; rmse low vs source 0; rmse high vs source 0; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 47.68; memory java change mb -2.92; memory native mb 313; memory native change mb 0.004; screen frames 36; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Expected only where there is something to fix; the chart has none
- **Remark:** Tried at 0, 150 and 200
- **Pictures:** images/DEV-016_low_mid_high.png (647 x 160 px, 21 KB)

#### DEV-017: Colour > Red primary hue

- **Status:** Pass, 905 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Red primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Red primary hue changed the chart (change 11.05)
- **Timings:** render default 211 ms; render low 129 ms; render mid 130 ms; render high 138 ms
- **Measured:** measure low 10.95; measure mid 7.69; measure high 11.05; rmse low vs source 10.95; rmse high vs source 11.05; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100; memory java mb 49.91; memory java change mb 2.20; memory native mb 313; memory native change mb 0.005; screen frames 38; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-017_low_mid_high.png (647 x 160 px, 56 KB)

#### DEV-018: Colour > Red primary saturation

- **Status:** Pass, 917 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Red primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Red primary saturation changed the chart (change 12.91)
- **Timings:** render default 216 ms; render low 139 ms; render mid 129 ms; render high 129 ms
- **Measured:** measure low 10.19; measure mid 9.35; measure high 12.91; rmse low vs source 10.19; rmse high vs source 12.91; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103; memory java mb 49.75; memory java change mb -0.197; memory native mb 313; memory native change mb 0.003; screen frames 35; screen dropped frames 3; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-018_low_mid_high.png (647 x 160 px, 57 KB)

#### DEV-019: Colour > Green primary hue

- **Status:** Pass, 936 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:47
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Green primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Green primary hue changed the chart (change 10.91)
- **Timings:** render default 238 ms; render low 142 ms; render mid 137 ms; render high 126 ms
- **Measured:** measure low 10.89; measure mid 6.63; measure high 10.91; rmse low vs source 10.89; rmse high vs source 10.91; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 98.57; memory java mb 54.08; memory java change mb 4.30; memory native mb 313; memory native change mb 0.008; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-019_low_mid_high.png (647 x 160 px, 60 KB)

#### DEV-020: Colour > Green primary saturation

- **Status:** Pass, 969 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:48
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Green primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Green primary saturation changed the chart (change 12.53)
- **Timings:** render default 198 ms; render low 146 ms; render mid 144 ms; render high 162 ms
- **Measured:** measure low 9.99; measure mid 8.99; measure high 12.53; rmse low vs source 9.99; rmse high vs source 12.53; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 50.15; memory java change mb 18.22; memory native mb 313; memory native change mb 0.015; screen frames 39; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-020_low_mid_high.png (647 x 160 px, 61 KB)

#### DEV-021: Colour > Blue primary hue

- **Status:** Pass, 995 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:49
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blue primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blue primary hue changed the chart (change 10.41)
- **Timings:** render default 224 ms; render low 170 ms; render mid 143 ms; render high 139 ms
- **Measured:** measure low 10.41; measure mid 6.38; measure high 10.28; rmse low vs source 10.41; rmse high vs source 10.28; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103; memory java mb 47.98; memory java change mb -2.17; memory native mb 313; memory native change mb -0.014; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-021_low_mid_high.png (647 x 160 px, 60 KB)

#### DEV-022: Colour > Blue primary saturation

- **Status:** Pass, 919 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:50
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blue primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blue primary saturation changed the chart (change 13.71)
- **Timings:** render default 203 ms; render low 144 ms; render mid 152 ms; render high 124 ms
- **Measured:** measure low 11.33; measure mid 9.43; measure high 13.71; rmse low vs source 11.33; rmse high vs source 13.71; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103; memory java mb 40.53; memory java change mb -7.48; memory native mb 313; memory native change mb 0.002; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-022_low_mid_high.png (647 x 160 px, 62 KB)

#### DEV-023: Colour > Vibrance

- **Status:** Pass, 1075 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:51
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Vibrance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vibrance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colours; no banding, clipping or skin shift at half strength
- **Actual:** Vibrance works: stronger colours, 0.03 at the low end to 0.24 at the high end
- **Timings:** render default 202 ms; render low 127 ms; render mid 161 ms; render high 152 ms
- **Measured:** measure low 0.032; measure mid 0.211; measure high 0.236; rmse low vs source 26.53; rmse high vs source 9.69; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 94.31; memory java mb 48.10; memory java change mb 7.53; memory native mb 313; memory native change mb 0.003; screen frames 37; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-023_low_mid_high.png (647 x 160 px, 63 KB)

#### DEV-024: Colour > Saturation

- **Status:** Pass, 1027 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:52
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colours; no banding, clipping or skin shift at half strength
- **Actual:** Saturation works: stronger colours, 0.00 at the low end to 0.28 at the high end
- **Timings:** render default 189 ms; render low 143 ms; render mid 146 ms; render high 157 ms
- **Measured:** measure low 0; measure mid 0.234; measure high 0.281; rmse low vs source 30.51; rmse high vs source 17.98; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 92.93; memory java mb 49.19; memory java change mb 1.06; memory native mb 313; memory native change mb 0.004; screen frames 37; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-024_low_mid_high.png (647 x 160 px, 58 KB)

#### DEV-025: Colour > Red hue

- **Status:** Pass, 1116 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:53
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Red hue changed the chart (change 51.97)
- **Timings:** render default 225 ms; render low 169 ms; render mid 162 ms; render high 156 ms
- **Measured:** measure low -34.43; measure mid 8.83; measure high 17.55; rmse low vs source 5.87; rmse high vs source 3.13; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 53.95; memory java mb 45.61; memory java change mb -3.62; memory native mb 313; memory native change mb 0.019; screen frames 43; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-025_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-026: Colour > Red saturation

- **Status:** Pass, 1022 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:54
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Red saturation works: stronger colour in its band, 0.02 at the low end to 1.00 at the high end
- **Timings:** render default 209 ms; render low 148 ms; render mid 156 ms; render high 159 ms
- **Measured:** measure low 0.017; measure mid 0.940; measure high 0.996; rmse low vs source 8.99; rmse high vs source 4.89; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 49.95; memory java mb 49.11; memory java change mb 3.47; memory native mb 313; memory native change mb -0.015; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-026_low_mid_high.png (647 x 160 px, 34 KB)

#### DEV-027: Colour > Red luminance

- **Status:** Pass, 1027 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:55
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Red luminance works: brighter in its colour band, 50.31 at the low end to 146.40 at the high end
- **Timings:** render default 218 ms; render low 150 ms; render mid 155 ms; render high 156 ms
- **Measured:** measure low 50.31; measure mid 115; measure high 146; rmse low vs source 6.81; rmse high vs source 7.10; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 38.29; memory java mb 47.99; memory java change mb -1.15; memory native mb 313; memory native change mb 0.003; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-027_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-028: Colour > Orange hue

- **Status:** Pass, 1055 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:56
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Orange hue changed the chart (change 25.86)
- **Timings:** render default 226 ms; render low 154 ms; render mid 160 ms; render high 162 ms
- **Measured:** measure low -8.02; measure mid 8.83; measure high 17.84; rmse low vs source 1.96; rmse high vs source 3.82; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 54.94; memory java mb 47.74; memory java change mb -0.287; memory native mb 313; memory native change mb 0.003; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-028_low_mid_high.png (647 x 160 px, 27 KB)

#### DEV-029: Colour > Orange saturation

- **Status:** Pass, 1002 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:57
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Orange saturation works: stronger colour in its band, 0.07 at the low end to 1.00 at the high end
- **Timings:** render default 204 ms; render low 150 ms; render mid 149 ms; render high 151 ms
- **Measured:** measure low 0.067; measure mid 0.939; measure high 0.995; rmse low vs source 9.97; rmse high vs source 6.84; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.02; memory java mb 50.66; memory java change mb 2.89; memory native mb 313; memory native change mb 0.003; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-029_low_mid_high.png (647 x 160 px, 37 KB)

#### DEV-030: Colour > Orange luminance

- **Status:** Pass, 999 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:58
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Orange luminance works: brighter in its colour band, 104.66 at the low end to 199.31 at the high end
- **Timings:** render default 195 ms; render low 145 ms; render mid 152 ms; render high 151 ms
- **Measured:** measure low 105; measure mid 169; measure high 199; rmse low vs source 11.03; rmse high vs source 12.83; mean luma source 125; mean luma mid 126; clip high mid pct 1.71; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 46.34; memory java mb 47.65; memory java change mb -3.01; memory native mb 313; memory native change mb 0.003; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-030_low_mid_high.png (647 x 160 px, 29 KB)

#### DEV-031: Colour > Yellow hue

- **Status:** Pass, 1067 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:32:59
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Yellow hue changed the chart (change 47.07)
- **Timings:** render default 221 ms; render low 176 ms; render mid 159 ms; render high 159 ms
- **Measured:** measure low -22.38; measure mid 10.87; measure high 24.69; rmse low vs source 5.41; rmse high vs source 4.57; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.56; memory java mb 46.28; memory java change mb -1.40; memory native mb 313; memory native change mb 0.007; screen frames 43; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-031_low_mid_high.png (647 x 160 px, 42 KB)

#### DEV-032: Colour > Yellow saturation

- **Status:** Pass, 1043 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:00
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 195 ms; render low 159 ms; render mid 164 ms; render high 158 ms
- **Measured:** measure low 0.002; measure mid 0.960; measure high 0.997; rmse low vs source 11.01; rmse high vs source 6.26; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.78; memory java mb 49.66; memory java change mb 3.35; memory native mb 313; memory native change mb 0.003; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-032_low_mid_high.png (647 x 160 px, 54 KB)

#### DEV-033: Colour > Yellow luminance

- **Status:** Pass, 1020 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:01
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow luminance works: brighter in its colour band, 140.96 at the low end to 255.00 at the high end
- **Timings:** render default 207 ms; render low 147 ms; render mid 167 ms; render high 145 ms
- **Measured:** measure low 141; measure mid 228; measure high 255; rmse low vs source 7.99; rmse high vs source 15.86; mean luma source 125; mean luma mid 126; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 40.09; memory java mb 50.63; memory java change mb 0.938; memory native mb 313; memory native change mb 0.002; screen frames 39; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-033_low_mid_high.png (647 x 160 px, 44 KB)

#### DEV-034: Colour > Green hue

- **Status:** Pass, 1045 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:02
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Green hue changed the chart (change 96.49)
- **Timings:** render default 212 ms; render low 154 ms; render mid 168 ms; render high 155 ms
- **Measured:** measure low -46.87; measure mid 37.51; measure high 49.62; rmse low vs source 9.18; rmse high vs source 12.74; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 42.98; memory java mb 49.12; memory java change mb -1.51; memory native mb 313; memory native change mb 0.002; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-034_low_mid_high.png (647 x 160 px, 42 KB)

#### DEV-035: Colour > Green saturation

- **Status:** Pass, 1024 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:03
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Green saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 205 ms; render low 155 ms; render mid 159 ms; render high 153 ms
- **Measured:** measure low 0.000; measure mid 0.960; measure high 0.998; rmse low vs source 15.58; rmse high vs source 11.17; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 44.91; memory java mb 49.10; memory java change mb -0.061; memory native mb 313; memory native change mb 0.003; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-035_low_mid_high.png (647 x 160 px, 53 KB)

#### DEV-036: Colour > Green luminance

- **Status:** Pass, 1025 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:04
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Green luminance works: brighter in its colour band, 115.60 at the low end to 240.25 at the high end
- **Timings:** render default 201 ms; render low 153 ms; render mid 168 ms; render high 151 ms
- **Measured:** measure low 116; measure mid 199; measure high 240; rmse low vs source 11.89; rmse high vs source 19.61; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 39.07; memory java mb 51.52; memory java change mb 2.40; memory native mb 313; memory native change mb 0.006; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-036_low_mid_high.png (647 x 160 px, 44 KB)

#### DEV-037: Colour > Aqua hue

- **Status:** Pass, 1029 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:05
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Aqua hue changed the chart (change 47.61)
- **Timings:** render default 221 ms; render low 151 ms; render mid 163 ms; render high 146 ms
- **Measured:** measure low -25.36; measure mid 10.95; measure high 22.24; rmse low vs source 4.49; rmse high vs source 4.56; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.05; memory java mb 47.32; memory java change mb -4.20; memory native mb 313; memory native change mb 0.008; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-037_low_mid_high.png (647 x 160 px, 24 KB)

#### DEV-038: Colour > Aqua saturation

- **Status:** Pass, 1054 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:07
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 213 ms; render low 151 ms; render mid 186 ms; render high 144 ms
- **Measured:** measure low 0; measure mid 0.960; measure high 0.998; rmse low vs source 9.43; rmse high vs source 4.27; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.43; memory java mb 47.78; memory java change mb 0.426; memory native mb 313; memory native change mb 0.003; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-038_low_mid_high.png (647 x 160 px, 34 KB)

#### DEV-039: Colour > Aqua luminance

- **Status:** Pass, 1021 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:08
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua luminance works: brighter in its colour band, 124.79 at the low end to 252.01 at the high end
- **Timings:** render default 202 ms; render low 145 ms; render mid 172 ms; render high 156 ms
- **Measured:** measure low 125; measure mid 211; measure high 252; rmse low vs source 6.42; rmse high vs source 13.96; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 41.01; memory java mb 49.73; memory java change mb 1.91; memory native mb 313; memory native change mb 0.003; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-039_low_mid_high.png (647 x 160 px, 24 KB)

#### DEV-040: Colour > Blue hue

- **Status:** Pass, 1037 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:09
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Blue hue changed the chart (change 54.37)
- **Timings:** render default 222 ms; render low 149 ms; render mid 147 ms; render high 153 ms
- **Measured:** measure low -31.91; measure mid 10.89; measure high 22.46; rmse low vs source 6.21; rmse high vs source 3.09; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 54.07; memory java mb 47.76; memory java change mb -2.00; memory native mb 313; memory native change mb 0.010; screen frames 38; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-040_low_mid_high.png (647 x 160 px, 23 KB)

#### DEV-041: Colour > Blue saturation

- **Status:** Pass, 1016 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:10
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Blue saturation works: stronger colour in its band, 0.03 at the low end to 0.84 at the high end
- **Timings:** render default 211 ms; render low 152 ms; render mid 155 ms; render high 151 ms
- **Measured:** measure low 0.028; measure mid 0.818; measure high 0.839; rmse low vs source 8.05; rmse high vs source 3.74; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 52.41; memory java mb 57.77; memory java change mb 9.97; memory native mb 313; memory native change mb 0.003; screen frames 39; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-041_low_mid_high.png (647 x 160 px, 35 KB)

#### DEV-042: Colour > Blue luminance

- **Status:** Pass, 1031 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:11
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Blue luminance works: brighter in its colour band, 63.95 at the low end to 138.84 at the high end
- **Timings:** render default 205 ms; render low 149 ms; render mid 165 ms; render high 159 ms
- **Measured:** measure low 63.95; measure mid 116; measure high 139; rmse low vs source 4.09; rmse high vs source 5.19; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 49.45; memory java mb 49.11; memory java change mb -8.69; memory native mb 313; memory native change mb 0.003; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-042_low_mid_high.png (647 x 160 px, 26 KB)

#### DEV-043: Colour > Purple hue

- **Status:** Pass, 1054 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:12
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Purple hue changed the chart (change 32.99)
- **Timings:** render default 244 ms; render low 153 ms; render mid 160 ms; render high 149 ms
- **Measured:** measure low -14.74; measure mid 8.73; measure high 18.25; rmse low vs source 2.30; rmse high vs source 2.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 55.39; memory java mb 48.31; memory java change mb -0.831; memory native mb 313; memory native change mb 0.002; screen frames 41; screen dropped frames 3; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-043_low_mid_high.png (647 x 160 px, 24 KB)

#### DEV-044: Colour > Purple saturation

- **Status:** Pass, 1023 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:13
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Purple saturation works: stronger colour in its band, 0.22 at the low end to 0.99 at the high end
- **Timings:** render default 198 ms; render low 158 ms; render mid 152 ms; render high 154 ms
- **Measured:** measure low 0.221; measure mid 0.902; measure high 0.987; rmse low vs source 6.64; rmse high vs source 4.55; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.62; memory java mb 47.77; memory java change mb -0.573; memory native mb 313; memory native change mb 0.003; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-044_low_mid_high.png (647 x 160 px, 33 KB)

#### DEV-045: Colour > Purple luminance

- **Status:** Pass, 1019 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:14
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Purple luminance works: brighter in its colour band, 55.97 at the low end to 123.19 at the high end
- **Timings:** render default 196 ms; render low 147 ms; render mid 171 ms; render high 151 ms
- **Measured:** measure low 55.97; measure mid 104; measure high 123; rmse low vs source 3.88; rmse high vs source 4.39; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.90; memory java mb 50.07; memory java change mb 2.27; memory native mb 313; memory native change mb 0.002; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-045_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-046: Colour > Magenta hue

- **Status:** Pass, 1030 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:15
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Magenta hue changed the chart (change 51.12)
- **Timings:** render default 217 ms; render low 149 ms; render mid 157 ms; render high 155 ms
- **Measured:** measure low -22.63; measure mid 14.71; measure high 28.48; rmse low vs source 3.17; rmse high vs source 5.66; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.69; memory java mb 47.74; memory java change mb -2.36; memory native mb 313; memory native change mb 0.003; screen frames 40; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-046_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-047: Colour > Magenta saturation

- **Status:** Pass, 1036 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:16
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta saturation works: stronger colour in its band, 0.14 at the low end to 0.99 at the high end
- **Timings:** render default 214 ms; render low 153 ms; render mid 159 ms; render high 160 ms
- **Measured:** measure low 0.136; measure mid 0.926; measure high 0.994; rmse low vs source 7.30; rmse high vs source 4.76; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.20; memory java mb 64.17; memory java change mb 16.40; memory native mb 313; memory native change mb 0.003; screen frames 41; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-047_low_mid_high.png (647 x 160 px, 35 KB)

#### DEV-048: Colour > Magenta luminance

- **Status:** Pass, 1014 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:17
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta luminance works: brighter in its colour band, 60.57 at the low end to 148.30 at the high end
- **Timings:** render default 214 ms; render low 153 ms; render mid 151 ms; render high 147 ms
- **Measured:** measure low 60.57; measure mid 121; measure high 148; rmse low vs source 4.94; rmse high vs source 5.84; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.41; memory java mb 54.09; memory java change mb -10.11; memory native mb 313; memory native change mb 0.007; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-048_low_mid_high.png (647 x 160 px, 27 KB)

#### DEV-049: Colour > Shadows hue

- **Status:** Pass, 1099 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Shadows hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Shadows saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows saturation 60 so the slider has something to work on 3. Set Shadows hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows hue changed the chart (change 9.44)
- **Timings:** render default 223 ms; render low 141 ms; render mid 157 ms; render high 143 ms
- **Measured:** measure low 4.47; measure mid 8.22; measure high 9.44; rmse low vs source 4.47; rmse high vs source 9.44; mean luma source 124; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.087; ramp step source 1.25; ramp step mid 1.18; gpu vs reference psnr db 96.35; memory java mb 49.88; memory java change mb 17.45; memory native mb 313; memory native change mb 0.016; screen frames 39; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-049_low_mid_high.png (647 x 160 px, 64 KB)

#### DEV-050: Colour > Shadows saturation

- **Status:** Pass, 1033 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:19
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Shadows saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Shadows hue 220
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220 so the slider has something to work on 3. Set Shadows saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows saturation changed the chart (change 10.36)
- **Timings:** render default 187 ms; render low 142 ms; render mid 168 ms; render high 152 ms
- **Measured:** measure low 0; measure mid 4.66; measure high 10.36; rmse low vs source 0; rmse high vs source 10.36; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.26; gpu vs reference psnr db 95.56; memory java mb 52.16; memory java change mb 2.24; memory native mb 313; memory native change mb 0.003; screen frames 40; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-050_low_mid_high.png (647 x 160 px, 56 KB)

#### DEV-051: Colour > Shadows luminance

- **Status:** Pass, 1034 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Shadows luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows luminance works: brighter in its tones, 18.98 at the low end to 50.25 at the high end
- **Timings:** render default 218 ms; render low 138 ms; render mid 158 ms; render high 143 ms
- **Measured:** measure low 18.98; measure mid 41.88; measure high 50.25; rmse low vs source 8.90; rmse high vs source 9.59; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.042; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.001; gpu vs reference psnr db 94.89; memory java mb 47.24; memory java change mb -4.96; memory native mb 313; memory native change mb -0.015; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-051_low_mid_high.png (647 x 160 px, 51 KB)

#### DEV-052: Colour > Midtones hue

- **Status:** Pass, 1087 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:21
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Midtones hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Midtones saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones saturation 60 so the slider has something to work on 3. Set Midtones hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones hue changed the chart (change 17.03)
- **Timings:** render default 228 ms; render low 141 ms; render mid 184 ms; render high 148 ms
- **Measured:** measure low 9.10; measure mid 14.57; measure high 17.03; rmse low vs source 9.10; rmse high vs source 17.03; mean luma source 124; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.42; ramp step mid 1.27; gpu vs reference psnr db 93.80; memory java mb 58.75; memory java change mb 11.48; memory native mb 313; memory native change mb 0.020; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-052_low_mid_high.png (647 x 160 px, 71 KB)

#### DEV-053: Colour > Midtones saturation

- **Status:** Pass, 1056 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:22
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Midtones saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Midtones hue 40
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones hue 40 so the slider has something to work on 3. Set Midtones saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones saturation changed the chart (change 21.45)
- **Timings:** render default 203 ms; render low 144 ms; render mid 154 ms; render high 166 ms
- **Measured:** measure low 0; measure mid 7.96; measure high 21.45; rmse low vs source 0; rmse high vs source 21.45; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.36; gpu vs reference psnr db 93.80; memory java mb 65.07; memory java change mb 6.29; memory native mb 313; memory native change mb -0.016; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-053_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-054: Colour > Midtones luminance

- **Status:** Pass, 1101 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Midtones luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Midtones luminance works: brighter in its tones, 100.59 at the low end to 151.59 at the high end
- **Timings:** render default 244 ms; render low 171 ms; render mid 144 ms; render high 153 ms
- **Measured:** measure low 101; measure mid 139; measure high 152; rmse low vs source 16.65; rmse high vs source 17.09; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.59; skin hue drift mid deg 0.005; gpu vs reference psnr db 93.80; memory java mb 48.16; memory java change mb -16.95; memory native mb 313; memory native change mb 0.003; screen frames 41; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-054_low_mid_high.png (647 x 160 px, 65 KB)

#### DEV-055: Colour > Highlights hue

- **Status:** Pass, 1090 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:24
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Highlights hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Highlights saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights saturation 60 so the slider has something to work on 3. Set Highlights hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights hue changed the chart (change 13.77)
- **Timings:** render default 225 ms; render low 150 ms; render mid 169 ms; render high 150 ms
- **Measured:** measure low 5.92; measure mid 11.82; measure high 13.77; rmse low vs source 5.92; rmse high vs source 13.77; mean luma source 124; mean luma mid 125; clip high mid pct 4.78; clip low mid pct 0.095; ramp step source 1.29; ramp step mid 1.38; gpu vs reference psnr db 94.31; memory java mb 32.42; memory java change mb -15.77; memory native mb 313; memory native change mb 0.007; screen frames 43; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-055_low_mid_high.png (647 x 160 px, 64 KB)

#### DEV-056: Colour > Highlights saturation

- **Status:** Pass, 1004 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:25
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Highlights saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Highlights hue 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights hue 50 so the slider has something to work on 3. Set Highlights saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights saturation changed the chart (change 15.15)
- **Timings:** render default 191 ms; render low 138 ms; render mid 148 ms; render high 150 ms
- **Measured:** measure low 0; measure mid 6.76; measure high 15.15; rmse low vs source 0; rmse high vs source 15.15; mean luma source 125; mean luma mid 125; clip high mid pct 4.92; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.23; gpu vs reference psnr db 95.56; memory java mb 62.62; memory java change mb 30.17; memory native mb 313; memory native change mb 0.015; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-056_low_mid_high.png (647 x 160 px, 52 KB)

#### DEV-057: Colour > Highlights luminance

- **Status:** Pass, 1057 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:26
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Highlights luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights luminance works: brighter in its tones, 205.90 at the low end to 228.63 at the high end
- **Timings:** render default 228 ms; render low 143 ms; render mid 152 ms; render high 157 ms
- **Measured:** measure low 206; measure mid 223; measure high 229; rmse low vs source 7.32; rmse high vs source 7.89; mean luma source 125; mean luma mid 127; clip high mid pct 0.080; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.55; skin hue drift mid deg 0.003; gpu vs reference psnr db 93.34; memory java mb 49.66; memory java change mb -12.99; memory native mb 313; memory native change mb -0.015; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-057_low_mid_high.png (647 x 160 px, 52 KB)

#### DEV-058: Colour > Global hue

- **Status:** Pass, 1120 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Global hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Global saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global saturation 60 so the slider has something to work on 3. Set Global hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Global hue changed the chart (change 25.54)
- **Timings:** render default 224 ms; render low 153 ms; render mid 168 ms; render high 168 ms
- **Measured:** measure low 12.60; measure mid 21.95; measure high 25.54; rmse low vs source 12.60; rmse high vs source 25.54; mean luma source 123; mean luma mid 125; clip high mid pct 4.78; clip low mid pct 0.087; ramp step source 1.34; ramp step mid 1.24; gpu vs reference psnr db 91.88; memory java mb 60.45; memory java change mb 10.75; memory native mb 313; memory native change mb 0.021; screen frames 43; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-058_low_mid_high.png (647 x 160 px, 97 KB)

#### DEV-059: Colour > Global saturation

- **Status:** Pass, 1091 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:29
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Global saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Global hue 30
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global hue 30 so the slider has something to work on 3. Set Global saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Global saturation changed the chart (change 28.27)
- **Timings:** render default 201 ms; render low 149 ms; render mid 152 ms; render high 161 ms
- **Measured:** measure low 0; measure mid 11.52; measure high 28.27; rmse low vs source 0; rmse high vs source 28.27; mean luma source 125; mean luma mid 123; clip high mid pct 4.94; clip low mid pct 0.107; ramp step source 1.00; ramp step mid 1.27; gpu vs reference psnr db 91.03; memory java mb 45.68; memory java change mb -14.80; memory native mb 313; memory native change mb 0.003; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-059_low_mid_high.png (647 x 160 px, 79 KB)

#### DEV-060: Colour > Global luminance

- **Status:** Pass, 1063 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:30
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Global luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter overall; no banding, clipping or skin shift at half strength
- **Actual:** Global luminance works: brighter overall, 104.74 at the low end to 145.46 at the high end
- **Timings:** render default 217 ms; render low 149 ms; render mid 144 ms; render high 168 ms
- **Measured:** measure low 105; measure mid 135; measure high 145; rmse low vs source 21.70; rmse high vs source 22.64; mean luma source 125; mean luma mid 135; clip high mid pct 0.080; clip low mid pct 0.042; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.072; gpu vs reference psnr db 91.88; memory java mb 60.62; memory java change mb 14.91; memory native mb 313; memory native change mb -0.015; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-060_low_mid_high.png (647 x 160 px, 75 KB)

#### DEV-061: Colour > Blending

- **Status:** Pass, 1082 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:31
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blending; range 0 to 100; default 50; values tried 0, 75, 100; also set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50 so the slider has something to work on 3. Set Blending to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blending changed the chart (change 1.59)
- **Timings:** render default 220 ms; render low 155 ms; render mid 154 ms; render high 153 ms
- **Measured:** measure low 1.59; measure mid 0.780; measure high 1.28; rmse low vs source 1.59; rmse high vs source 1.28; mean luma source 124; mean luma mid 125; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.31; ramp step mid 1.23; gpu vs reference psnr db 94.31; memory java mb 48.09; memory java change mb -12.56; memory native mb 313; memory native change mb 0.017; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-061_low_mid_high.png (647 x 160 px, 86 KB)

#### DEV-062: Colour > Balance

- **Status:** Pass, 1100 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:32
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Balance; range -100 to 100; default 0; values tried -100, 50, 100; also set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50 so the slider has something to work on 3. Set Balance to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Balance changed the chart (change 6.12)
- **Timings:** render default 224 ms; render low 151 ms; render mid 151 ms; render high 155 ms
- **Measured:** measure low 6.12; measure mid 2.47; measure high 5.02; rmse low vs source 6.12; rmse high vs source 5.02; mean luma source 124; mean luma mid 124; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.31; ramp step mid 1.23; gpu vs reference psnr db 93.80; memory java mb 51.36; memory java change mb 3.24; memory native mb 313; memory native change mb 0.006; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-062_low_mid_high.png (647 x 160 px, 91 KB)

#### DEV-063: Colour > Black & white

- **Status:** Pass, 1004 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:33
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Black & white; range 0 to 1; default 0; values tried 0, 0.5, 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white to 0, then 0.5, then 1 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets colour goes away (black and white); no banding, clipping or skin shift at half strength
- **Actual:** Black & white works: colour goes away (black and white), -0.18 at the low end to -0.00 at the high end
- **Timings:** render default 224 ms; render low 145 ms; render mid 159 ms; render high 144 ms
- **Measured:** measure low -0.183; measure mid 0; measure high 0; rmse low vs source 0; rmse high vs source 31.29; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 47.72; memory java change mb -3.67; memory native mb 313; memory native change mb -0.013; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 0.50 and 1
- **Pictures:** images/DEV-063_low_mid_high.png (647 x 160 px, 36 KB)

#### DEV-064: Colour > Red

- **Status:** Pass, 1007 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:34
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Red to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Red works: brighter in its colour band, 77.20 at the low end to 167.00 at the high end
- **Timings:** render default 215 ms; render low 148 ms; render mid 155 ms; render high 154 ms
- **Measured:** measure low 77.20; measure mid 139; measure high 167; rmse low vs source 4.73; rmse high vs source 6.61; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 47.29; memory java mb 49.05; memory java change mb 1.30; memory native mb 313; memory native change mb 0.002; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-064_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-065: Colour > Orange

- **Status:** Pass, 988 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:35
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Orange to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Orange works: brighter in its colour band, 108.77 at the low end to 207.79 at the high end
- **Timings:** render default 219 ms; render low 155 ms; render mid 142 ms; render high 148 ms
- **Measured:** measure low 109; measure mid 177; measure high 208; rmse low vs source 6.34; rmse high vs source 8.09; mean luma source 127; mean luma mid 128; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 46.68; memory java mb 51.85; memory java change mb 2.76; memory native mb 313; memory native change mb 0.003; screen frames 38; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-065_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-066: Colour > Yellow

- **Status:** Pass, 1013 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:36
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Yellow to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow works: brighter in its colour band, 136.89 at the low end to 255.00 at the high end
- **Timings:** render default 227 ms; render low 145 ms; render mid 166 ms; render high 149 ms
- **Measured:** measure low 137; measure mid 239; measure high 255; rmse low vs source 8.90; rmse high vs source 8.44; mean luma source 127; mean luma mid 128; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 45.86; memory java mb 47.81; memory java change mb -4.07; memory native mb 313; memory native change mb 0.001; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-066_low_mid_high.png (647 x 160 px, 29 KB)

#### DEV-067: Colour > Green

- **Status:** Pass, 987 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:37
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Green to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Green works: brighter in its colour band, 124.74 at the low end to 255.00 at the high end
- **Timings:** render default 200 ms; render low 163 ms; render mid 149 ms; render high 148 ms
- **Measured:** measure low 125; measure mid 219; measure high 255; rmse low vs source 11.84; rmse high vs source 14.53; mean luma source 127; mean luma mid 129; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 42.00; memory java mb 47.78; memory java change mb -0.066; memory native mb 313; memory native change mb 0.000; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-067_low_mid_high.png (647 x 160 px, 30 KB)

#### DEV-068: Colour > Aqua

- **Status:** Pass, 1023 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:38
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Aqua to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua works: brighter in its colour band, 136.16 at the low end to 255.00 at the high end
- **Timings:** render default 213 ms; render low 150 ms; render mid 165 ms; render high 167 ms
- **Measured:** measure low 136; measure mid 223; measure high 255; rmse low vs source 6.66; rmse high vs source 8.20; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 45.42; memory java mb 59.59; memory java change mb 11.78; memory native mb 313; memory native change mb 0.019; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-068_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-069: Colour > Blue

- **Status:** Pass, 997 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:39
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Blue to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Blue works: brighter in its colour band, 70.01 at the low end to 152.00 at the high end
- **Timings:** render default 220 ms; render low 140 ms; render mid 145 ms; render high 168 ms
- **Measured:** measure low 70.01; measure mid 126; measure high 152; rmse low vs source 4.26; rmse high vs source 5.99; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.16; memory java mb 50.12; memory java change mb -9.51; memory native mb 313; memory native change mb -0.016; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-069_low_mid_high.png (647 x 160 px, 17 KB)

#### DEV-070: Colour > Purple

- **Status:** Pass, 996 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:40
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Purple to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Purple works: brighter in its colour band, 74.17 at the low end to 137.96 at the high end
- **Timings:** render default 209 ms; render low 163 ms; render mid 142 ms; render high 151 ms
- **Measured:** measure low 74.17; measure mid 119; measure high 138; rmse low vs source 3.46; rmse high vs source 4.52; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.62; memory java mb 47.79; memory java change mb -2.36; memory native mb 313; memory native change mb 0.002; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-070_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-071: Colour > Magenta

- **Status:** Pass, 1000 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:41
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Magenta to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta works: brighter in its colour band, 86.64 at the low end to 169.00 at the high end
- **Timings:** render default 224 ms; render low 166 ms; render mid 149 ms; render high 144 ms
- **Measured:** measure low 86.64; measure mid 144; measure high 169; rmse low vs source 4.52; rmse high vs source 6.01; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.13; memory java mb 64.21; memory java change mb 16.39; memory native mb 313; memory native change mb 0.001; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-071_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-072: Effects > Texture

- **Status:** Pass, 979 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:42
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Texture; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Texture to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Texture works: more fine detail, 82.95 at the low end to 148.73 at the high end
- **Timings:** render default 213 ms; render low 136 ms; render mid 140 ms; render high 149 ms
- **Measured:** measure low 82.95; measure mid 139; measure high 149; rmse low vs source 3.64; rmse high vs source 17.47; mean luma source 125; mean luma mid 124; clip high mid pct 4.82; clip low mid pct 2.69; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.075; gpu vs reference psnr db 98.57; memory java mb 52.06; memory java change mb -12.19; memory native mb 313; memory native change mb 0.003; screen frames 37; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-072_low_mid_high.png (647 x 160 px, 75 KB)

#### DEV-073: Effects > Clarity

- **Status:** Pass, 1033 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:43
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Clarity; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Clarity to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Clarity works: more fine detail, 87.36 at the low end to 90.39 at the high end
- **Timings:** render default 201 ms; render low 156 ms; render mid 131 ms; render high 147 ms
- **Measured:** measure low 87.36; measure mid 89.28; measure high 90.39; rmse low vs source 1.91; rmse high vs source 3.91; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.48; skin hue drift mid deg 0.007; gpu vs reference psnr db 97.32; memory java mb 49.52; memory java change mb -2.57; memory native mb 313; memory native change mb 0.003; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-073_low_mid_high.png (647 x 160 px, 74 KB)

#### DEV-074: Effects > Dehaze

- **Status:** Pass, 1089 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:44
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Dehaze; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Dehaze to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more contrast; no banding, clipping or skin shift at half strength
- **Actual:** Dehaze works: more contrast, 40.09 at the low end to 70.68 at the high end
- **Timings:** render default 208 ms; render low 138 ms; render mid 155 ms; render high 143 ms
- **Measured:** measure low 40.09; measure mid 73.11; measure high 70.68; rmse low vs source 65.54; rmse high vs source 23.04; mean luma source 125; mean luma mid 114; clip high mid pct 0; clip low mid pct 0.118; ramp step source 1.00; ramp step mid 5.66; skin hue drift mid deg 1.22; gpu vs reference psnr db 97.32; memory java mb 49.17; memory java change mb -0.381; memory native mb 313; memory native change mb 0.002; screen frames 40; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-074_low_mid_high.png (647 x 160 px, 81 KB)

#### DEV-075: Effects > Vignette

- **Status:** Pass, 1053 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Vignette; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets lighter corners; no banding, clipping or skin shift at half strength
- **Actual:** Vignette works: lighter corners, 42.32 at the low end to 115.23 at the high end
- **Timings:** render default 205 ms; render low 136 ms; render mid 134 ms; render high 153 ms
- **Measured:** measure low 42.32; measure mid 107; measure high 115; rmse low vs source 45.33; rmse high vs source 18.26; mean luma source 125; mean luma mid 131; clip high mid pct 0.881; clip low mid pct 0.064; ramp step source 1.00; ramp step mid 1.52; skin hue drift mid deg 0.054; gpu vs reference psnr db 99; memory java mb 32.55; memory java change mb -16.66; memory native mb 313; memory native change mb -0.002; screen frames 36; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-075_low_mid_high.png (647 x 160 px, 82 KB)

#### DEV-076: Effects > Midpoint

- **Status:** Pass, 987 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Midpoint; range 0 to 100; default 50; values tried 0, 75, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Midpoint to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midpoint changed the chart (change 28.83)
- **Timings:** render default 207 ms; render low 135 ms; render mid 129 ms; render high 142 ms
- **Measured:** measure low 28.83; measure mid 17.33; measure high 27.33; rmse low vs source 28.83; rmse high vs source 27.33; mean luma source 104; mean luma mid 117; clip high mid pct 0; clip low mid pct 0.251; ramp step source 1.03; ramp step mid 1.17; gpu vs reference psnr db 97.32; memory java mb 32.49; memory java change mb -0.094; memory native mb 313; memory native change mb 0.011; screen frames 35; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-076_low_mid_high.png (647 x 160 px, 69 KB)

#### DEV-077: Effects > Feather

- **Status:** Pass, 1030 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:47
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Feather; range 0 to 100; default 50; values tried 0, 75, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Feather to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Feather changed the chart (change 9.98)
- **Timings:** render default 213 ms; render low 155 ms; render mid 148 ms; render high 146 ms
- **Measured:** measure low 9.98; measure mid 3.25; measure high 5.57; rmse low vs source 9.98; rmse high vs source 5.57; mean luma source 104; mean luma mid 103; clip high mid pct 0; clip low mid pct 0.770; ramp step source 1.03; ramp step mid 1.07; gpu vs reference psnr db 94.89; memory java mb 60.14; memory java change mb 27.62; memory native mb 313; memory native change mb 0.015; screen frames 39; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-077_low_mid_high.png (647 x 160 px, 80 KB)

#### DEV-078: Effects > Roundness

- **Status:** Pass, 1032 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:48
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Roundness; range -100 to 100; default 0; values tried -100, 50, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Roundness to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Roundness changed the chart (change 10.84)
- **Timings:** render default 211 ms; render low 128 ms; render mid 137 ms; render high 153 ms
- **Measured:** measure low 10.84; measure mid 2.89; measure high 6.11; rmse low vs source 10.84; rmse high vs source 6.11; mean luma source 104; mean luma mid 104; clip high mid pct 0; clip low mid pct 1.16; ramp step source 1.03; ramp step mid 1.03; gpu vs reference psnr db 98.57; memory java mb 47.52; memory java change mb -12.65; memory native mb 313; memory native change mb -0.016; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-078_low_mid_high.png (647 x 160 px, 75 KB)

#### DEV-079: Effects > Highlights

- **Status:** Pass, 1186 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:49
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Highlights; range 0 to 100; default 0; values tried 0, 50, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Highlights to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights changed the chart (change 18.76)
- **Timings:** render default 260 ms; render low 143 ms; render mid 182 ms; render high 162 ms
- **Measured:** measure low 0; measure mid 8.74; measure high 18.76; rmse low vs source 0; rmse high vs source 18.76; mean luma source 104; mean luma mid 107; clip high mid pct 0; clip low mid pct 1.17; ramp step source 1.03; ramp step mid 1.21; gpu vs reference psnr db 97.32; memory java mb 32.49; memory java change mb -15.06; memory native mb 313; memory native change mb 0.006; screen frames 43; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-079_low_mid_high.png (647 x 160 px, 51 KB)

#### DEV-080: Effects > Grain

- **Status:** Pass, 969 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:50
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Grain; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more grain on the flat grey patch; no banding, clipping or skin shift at half strength
- **Actual:** Grain works: more grain on the flat grey patch, 0.00 at the low end to 8.02 at the high end
- **Timings:** render default 201 ms; render low 126 ms; render mid 152 ms; render high 135 ms
- **Measured:** measure low 0; measure mid 4.03; measure high 8.02; rmse low vs source 0; rmse high vs source 6.55; mean luma source 125; mean luma mid 125; clip high mid pct 0.806; clip low mid pct 0.278; ramp step source 1.00; ramp step mid 3.62; skin hue drift mid deg 0; gpu vs reference psnr db 103; memory java mb 50.21; memory java change mb 17.69; memory native mb 314; memory native change mb 0.015; screen frames 37; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-080_low_mid_high.png (647 x 160 px, 113 KB)

#### DEV-081: Effects > Size

- **Status:** Pass, 998 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:51
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Size; range 0 to 100; default 25; values tried 0, 62.5, 100; also set Grain 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain 60 so the slider has something to work on 3. Set Size to 0, then 62.5, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Size changed the chart (change 5.54)
- **Timings:** render default 213 ms; render low 137 ms; render mid 163 ms; render high 148 ms
- **Measured:** measure low 4.81; measure mid 5.55; measure high 5.54; rmse low vs source 4.81; rmse high vs source 5.54; mean luma source 125; mean luma mid 125; clip high mid pct 1.01; clip low mid pct 0.433; ramp step source 4.14; ramp step mid 4.14; gpu vs reference psnr db 94.89; memory java mb 62.22; memory java change mb 11.97; memory native mb 314; memory native change mb 0.002; screen frames 39; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 62.50 and 100
- **Pictures:** images/DEV-081_low_mid_high.png (647 x 160 px, 123 KB)

#### DEV-082: Effects > Roughness

- **Status:** Pass, 980 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:52
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Roughness; range 0 to 100; default 50; values tried 0, 75, 100; also set Grain 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain 60 so the slider has something to work on 3. Set Roughness to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Roughness changed the chart (change 1.56)
- **Timings:** render default 203 ms; render low 148 ms; render mid 139 ms; render high 135 ms
- **Measured:** measure low 1.56; measure mid 0.856; measure high 1.56; rmse low vs source 1.56; rmse high vs source 1.56; mean luma source 125; mean luma mid 125; clip high mid pct 0.911; clip low mid pct 0.411; ramp step source 4.14; ramp step mid 3.97; gpu vs reference psnr db 99; memory java mb 51.30; memory java change mb -10.95; memory native mb 314; memory native change mb 0.002; screen frames 38; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-082_low_mid_high.png (647 x 160 px, 128 KB)

#### DEV-083: Detail > Sharpening

- **Status:** Pass, 1004 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:53
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Sharpening; range 0 to 150; default 0; values tried 0, 75, 150
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening to 0, then 75, then 150 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Sharpening works: more fine detail, 88.10 at the low end to 148.75 at the high end
- **Timings:** render default 208 ms; render low 130 ms; render mid 151 ms; render high 152 ms
- **Measured:** measure low 88.10; measure mid 145; measure high 149; rmse low vs source 0; rmse high vs source 16.08; mean luma source 125; mean luma mid 124; clip high mid pct 3.06; clip low mid pct 5.30; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.118; gpu vs reference psnr db 95.56; memory java mb 51.27; memory java change mb -0.070; memory native mb 313; memory native change mb -0.014; screen frames 37; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at 0, 75 and 150
- **Pictures:** images/DEV-083_low_mid_high.png (647 x 160 px, 71 KB)

#### DEV-084: Detail > Radius

- **Status:** Pass, 1067 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:54
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Radius; range 0.5 to 3; default 1; values tried 0.5, 2, 3; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Radius to 0.5, then 2, then 3 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Radius changed the chart (change 4.31)
- **Timings:** render default 225 ms; render low 143 ms; render mid 157 ms; render high 176 ms
- **Measured:** measure low 4.31; measure mid 2.21; measure high 3.12; rmse low vs source 4.31; rmse high vs source 3.12; mean luma source 124; mean luma mid 124; clip high mid pct 5.13; clip low mid pct 8.89; ramp step source 1.00; ramp step mid 1.07; gpu vs reference psnr db 100; memory java mb 51.00; memory java change mb -0.295; memory native mb 313; memory native change mb 0.002; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0.50, 2 and 3
- **Pictures:** images/DEV-084_low_mid_high.png (647 x 160 px, 76 KB)

#### DEV-085: Detail > Detail

- **Status:** Pass, 1008 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 25; values tried 0, 62.5, 100; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Detail to 0, then 62.5, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 0.60)
- **Timings:** render default 210 ms; render low 152 ms; render mid 158 ms; render high 143 ms
- **Measured:** measure low 0.386; measure mid 0.452; measure high 0.604; rmse low vs source 0.386; rmse high vs source 0.604; mean luma source 124; mean luma mid 124; clip high mid pct 3.09; clip low mid pct 8.23; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 51.01; memory java change mb -0.025; memory native mb 313; memory native change mb 0.001; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 62.50 and 100
- **Pictures:** images/DEV-085_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-086: Detail > Masking

- **Status:** Pass, 1047 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:56
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Masking; range 0 to 100; default 0; values tried 0, 50, 100; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Masking to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Masking changed the chart (change 8.40)
- **Timings:** render default 221 ms; render low 145 ms; render mid 156 ms; render high 160 ms
- **Measured:** measure low 0; measure mid 8.06; measure high 8.40; rmse low vs source 0; rmse high vs source 8.40; mean luma source 124; mean luma mid 124; clip high mid pct 0.786; clip low mid pct 4.61; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 61.56; memory java change mb 10.51; memory native mb 314; memory native change mb 0.007; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-086_low_mid_high.png (647 x 160 px, 52 KB)

#### DEV-087: Detail > Noise reduction

- **Status:** Pass, 1065 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:57
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Noise reduction; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Noise reduction to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets less noise in the noisy patch; no banding, clipping or skin shift at half strength
- **Actual:** Noise reduction works: less noise in the noisy patch, -8.15 at the low end to -4.25 at the high end
- **Timings:** render default 191 ms; render low 124 ms; render mid 166 ms; render high 166 ms
- **Measured:** measure low -8.15; measure mid -6.61; measure high -4.25; rmse low vs source 0; rmse high vs source 1.95; mean luma source 125; mean luma mid 125; clip high mid pct 0.061; clip low mid pct 0.093; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0; gpu vs reference psnr db 103; memory java mb 40.67; memory java change mb 8.13; memory native mb 314; memory native change mb -0.002; screen frames 37; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-087_low_mid_high.png (647 x 160 px, 60 KB)

#### DEV-088: Detail > Detail

- **Status:** Pass, 1080 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:33:59
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 50; values tried 0, 75, 100; also set Noise reduction 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Noise reduction 60 so the slider has something to work on 3. Set Detail to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 0.80)
- **Timings:** render default 216 ms; render low 138 ms; render mid 183 ms; render high 133 ms
- **Measured:** measure low 0.550; measure mid 0.444; measure high 0.804; rmse low vs source 0.550; rmse high vs source 0.804; mean luma source 125; mean luma mid 125; clip high mid pct 0.058; clip low mid pct 0.089; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100; memory java mb 61.05; memory java change mb 20.35; memory native mb 314; memory native change mb 0.019; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-088_low_mid_high.png (647 x 160 px, 57 KB)

#### DEV-089: Detail > Colour noise

- **Status:** Pass, 1060 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:00
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Colour noise; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Colour noise to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets less colour noise in the noisy patch; no banding, clipping or skin shift at half strength
- **Actual:** Colour noise works: less colour noise in the noisy patch, -5.22 at the low end to -1.29 at the high end
- **Timings:** render default 202 ms; render low 137 ms; render mid 152 ms; render high 142 ms
- **Measured:** measure low -5.22; measure mid -2.36; measure high -1.29; rmse low vs source 0; rmse high vs source 1.93; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.056; gpu vs reference psnr db 99; memory java mb 53.68; memory java change mb -7.41; memory native mb 314; memory native change mb -0.015; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-089_low_mid_high.png (647 x 160 px, 56 KB)

#### DEV-090: Detail > Detail

- **Status:** Pass, 1117 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:01
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 50; values tried 0, 75, 100; also set Colour noise 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Colour noise 60 so the slider has something to work on 3. Set Detail to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 1.07)
- **Timings:** render default 220 ms; render low 159 ms; render mid 159 ms; render high 153 ms
- **Measured:** measure low 0.851; measure mid 0.576; measure high 1.07; rmse low vs source 0.851; rmse high vs source 1.07; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100; memory java mb 49.75; memory java change mb -3.96; memory native mb 314; memory native change mb 0.018; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-090_low_mid_high.png (647 x 160 px, 48 KB)

#### DEV-MIX-01: Combined edit: Bright and airy

- **Status:** Pass, 2212 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:02
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure 0.6; Highlights -40; Shadows 40; Vibrance 20
- **Steps:** 1. Set Exposure 0.6, Highlights -40, Shadows 40, Vibrance 20 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Bright and airy: 5 of 5 pictures fine (chart: change 20.0, brightness 125 to 143, contrast 74 to 71, saturation 0.18 to 0.19)
- **Timings:** render chart 226 ms; render astronaut 452 ms; render coffee 266 ms; render chelsea 220 ms; render rocket 301 ms
- **Measured:** chart change rmse 20.03; chart mean luma before 125; chart mean luma after 143; chart contrast before 73.52; chart contrast after 70.52; chart saturation before 0.183; chart saturation after 0.189; chart warmth shift 2.50; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.032; chart highlight detail kept pct 34.30; chart shadow detail kept pct 164; chart ramp step before 1.00; chart ramp step after 1.93; chart skin hue drift deg 0.067; astronaut change rmse 19.35; astronaut mean luma before 113; astronaut mean luma after 128; astronaut contrast before 75.37; astronaut contrast after 76.90; astronaut saturation before 0.357; astronaut saturation after 0.354; astronaut warmth shift 7.67; astronaut clip high before pct 0.861; astronaut clip high after pct 0.014; astronaut clip low before pct 12.36; astronaut clip low after pct 11.11; astronaut skin hue drift deg 0.223; coffee change rmse 23.19; coffee mean luma before 98.31; coffee mean luma after 117; coffee contrast before 58.28; coffee contrast after 57.17; coffee saturation before 0.727; coffee saturation after 0.722; coffee warmth shift 24.83; coffee clip high before pct 0.270; coffee clip high after pct 0.023; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.054; chelsea change rmse 19.57; chelsea mean luma before 117; chelsea mean luma after 136; chelsea contrast before 32.14; chelsea contrast after 28.96; chelsea saturation before 0.432; chelsea saturation after 0.445; chelsea warmth shift 14.10; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.052; rocket change rmse 28.59; rocket mean luma before 56.39; rocket mean luma after 79.20; rocket contrast before 32.30; rocket contrast after 33.52; rocket saturation before 0.623; rocket saturation after 0.645; rocket warmth shift -25.01; rocket clip high before pct 0.298; rocket clip high after pct 0.054; rocket clip low before pct 0.090; rocket clip low after pct 0.034; rocket skin hue drift deg 0.023; gpu vs reference psnr db 94.89; memory java mb 45.23; memory java change mb -4.55; memory native mb 314; memory native change mb -0.015; screen frames 91; screen dropped frames 9; screen longest frame ms 66.67
- **Remark:** Highlights are compressed (34% of their detail kept)
- **Remark:** Settings: Exposure 0.60, Highlights -40, Shadows 40, Vibrance 20
- **Pictures:** images/DEV-MIX-01_results.png (1109 x 160 px, 323 KB)

#### DEV-MIX-02: Combined edit: Moody contrast

- **Status:** Pass, 2036 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:04
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure -0.3; Contrast 40; Clarity 25; Vignette -30
- **Steps:** 1. Set Exposure -0.3, Contrast 40, Clarity 25, Vignette -30 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Moody contrast: 5 of 5 pictures fine (chart: change 24.0, brightness 125 to 104, contrast 74 to 69, saturation 0.18 to 0.19)
- **Timings:** render chart 241 ms; render astronaut 360 ms; render coffee 240 ms; render chelsea 205 ms; render rocket 248 ms
- **Measured:** chart change rmse 24.01; chart mean luma before 125; chart mean luma after 104; chart contrast before 73.52; chart contrast after 69.31; chart saturation before 0.183; chart saturation after 0.186; chart warmth shift -1.44; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 4.45; chart highlight detail kept pct 147; chart shadow detail kept pct 38.83; chart ramp step before 1.00; chart ramp step after 1.34; chart skin hue drift deg 0.008; astronaut change rmse 21.78; astronaut mean luma before 113; astronaut mean luma after 95.82; astronaut contrast before 75.37; astronaut contrast after 69.84; astronaut saturation before 0.357; astronaut saturation after 0.364; astronaut warmth shift -7.67; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 14.02; astronaut skin hue drift deg 0.004; coffee change rmse 23.48; coffee mean luma before 98.31; coffee mean luma after 79.25; coffee contrast before 58.28; coffee contrast after 54.75; coffee saturation before 0.727; coffee saturation after 0.745; coffee warmth shift -21.38; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0.105; coffee skin hue drift deg 0.001; chelsea change rmse 24.00; chelsea mean luma before 117; chelsea mean luma after 95.08; chelsea contrast before 32.14; chelsea contrast after 32.39; chelsea saturation before 0.432; chelsea saturation after 0.444; chelsea warmth shift -10.45; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.001; chelsea skin hue drift deg 0.002; rocket change rmse 20.76; rocket mean luma before 56.39; rocket mean luma after 38.52; rocket contrast before 32.30; rocket contrast after 29.82; rocket saturation before 0.623; rocket saturation after 0.658; rocket warmth shift 12.45; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0.432; rocket skin hue drift deg 0.007; gpu vs reference psnr db 93.80; memory java mb 45.23; memory java change mb -0.066; memory native mb 314; memory native change mb 0.002; screen frames 82; screen dropped frames 7; screen longest frame ms 66.67
- **Remark:** Shadows are compressed (39% of their detail kept)
- **Remark:** Settings: Exposure -0.30, Contrast 40, Clarity 25, Vignette -30
- **Pictures:** images/DEV-MIX-02_results.png (1109 x 160 px, 315 KB)

#### DEV-MIX-03: Combined edit: Warm sunset

- **Status:** Pass, 2203 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:06
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Temp 35; Tint 8; Saturation 15; Dehaze 15
- **Steps:** 1. Set Temp 35, Tint 8, Saturation 15, Dehaze 15 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Warm sunset: 5 of 5 pictures fine (chart: change 7.7, brightness 125 to 122, contrast 74 to 74, saturation 0.18 to 0.28)
- **Timings:** render chart 243 ms; render astronaut 402 ms; render coffee 273 ms; render chelsea 258 ms; render rocket 278 ms
- **Measured:** chart change rmse 7.67; chart mean luma before 125; chart mean luma after 122; chart contrast before 73.52; chart contrast after 74.12; chart saturation before 0.183; chart saturation after 0.282; chart warmth shift 11.23; chart clip high before pct 0.063; chart clip high after pct 4.97; chart clip low before pct 0.095; chart clip low after pct 0.111; chart highlight detail kept pct 95.10; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 2.77; chart skin hue drift deg 1.11; astronaut change rmse 5.67; astronaut mean luma before 113; astronaut mean luma after 111; astronaut contrast before 75.37; astronaut contrast after 74.84; astronaut saturation before 0.357; astronaut saturation after 0.406; astronaut warmth shift 9.63; astronaut clip high before pct 0.861; astronaut clip high after pct 1.50; astronaut clip low before pct 12.36; astronaut clip low after pct 12.40; astronaut skin hue drift deg 1.34; coffee change rmse 5.16; coffee mean luma before 98.31; coffee mean luma after 96.44; coffee contrast before 58.28; coffee contrast after 57.95; coffee saturation before 0.727; coffee saturation after 0.775; coffee warmth shift 8.51; coffee clip high before pct 0.270; coffee clip high after pct 2.07; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.523; chelsea change rmse 5.28; chelsea mean luma before 117; chelsea mean luma after 115; chelsea contrast before 32.14; chelsea contrast after 32.25; chelsea saturation before 0.432; chelsea saturation after 0.497; chelsea warmth shift 10.40; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.61; rocket change rmse 4.26; rocket mean luma before 56.39; rocket mean luma after 54.71; rocket contrast before 32.30; rocket contrast after 32.28; rocket saturation before 0.623; rocket saturation after 0.667; rocket warmth shift -2.12; rocket clip high before pct 0.298; rocket clip high after pct 0.375; rocket clip low before pct 0.090; rocket clip low after pct 0.101; rocket skin hue drift deg 0.855; gpu vs reference psnr db 92.20; memory java mb 53.77; memory java change mb 8.47; memory native mb 314; memory native change mb 0.003; screen frames 92; screen dropped frames 7; screen longest frame ms 66.67
- **Remark:** Settings: Temp 35, Tint 8, Saturation 15, Dehaze 15
- **Pictures:** images/DEV-MIX-03_results.png (1109 x 160 px, 326 KB)

#### DEV-MIX-04: Combined edit: Film

- **Status:** Pass, 2175 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:08
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Contrast -15; Blacks 25; Grain 35; Shadows saturation 30; Shadows hue 200
- **Steps:** 1. Set Contrast -15, Blacks 25, Grain 35, Shadows saturation 30, Shadows hue 200 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Film: 5 of 5 pictures fine (chart: change 7.2, brightness 125 to 125, contrast 74 to 67, saturation 0.18 to 0.25)
- **Timings:** render chart 234 ms; render astronaut 426 ms; render coffee 287 ms; render chelsea 225 ms; render rocket 282 ms
- **Measured:** chart change rmse 7.19; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 67.03; chart saturation before 0.183; chart saturation after 0.253; chart warmth shift -3.05; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 95.73; chart shadow detail kept pct 94.20; chart ramp step before 1.00; chart ramp step after 2.69; chart skin hue drift deg 0.255; astronaut change rmse 6.92; astronaut mean luma before 113; astronaut mean luma after 114; astronaut contrast before 75.37; astronaut contrast after 69.57; astronaut saturation before 0.357; astronaut saturation after 0.375; astronaut warmth shift -1.72; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.693; coffee change rmse 6.99; coffee mean luma before 98.31; coffee mean luma after 101; coffee contrast before 58.28; coffee contrast after 52.51; coffee saturation before 0.727; coffee saturation after 0.693; coffee warmth shift -0.996; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.035; chelsea change rmse 4.05; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 29.28; chelsea saturation before 0.432; chelsea saturation after 0.421; chelsea warmth shift -0.996; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.301; rocket change rmse 9.53; rocket mean luma before 56.39; rocket mean luma after 62.08; rocket contrast before 32.30; rocket contrast after 29.14; rocket saturation before 0.623; rocket saturation after 0.691; rocket warmth shift -14.46; rocket clip high before pct 0.298; rocket clip high after pct 0.001; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 2.12; gpu vs reference psnr db 91.88; memory java mb 69.33; memory java change mb 15.50; memory native mb 314; memory native change mb 0.019; screen frames 93; screen dropped frames 6; screen longest frame ms 50.00
- **Remark:** Settings: Contrast -15, Blacks 25, Grain 35, Shadows saturation 30, Shadows hue 200
- **Pictures:** images/DEV-MIX-04_results.png (1109 x 160 px, 353 KB)

#### DEV-MIX-05: Combined edit: Night clean-up

- **Status:** Pass, 2508 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Shadows 50; Noise reduction 60; Colour noise 60; Sharpening 40
- **Steps:** 1. Set Shadows 50, Noise reduction 60, Colour noise 60, Sharpening 40 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Night clean-up: 5 of 5 pictures fine (chart: change 10.8, brightness 125 to 130, contrast 74 to 73, saturation 0.18 to 0.18)
- **Timings:** render chart 266 ms; render astronaut 465 ms; render coffee 330 ms; render chelsea 237 ms; render rocket 308 ms
- **Measured:** chart change rmse 10.80; chart mean luma before 125; chart mean luma after 130; chart contrast before 73.52; chart contrast after 73.39; chart saturation before 0.183; chart saturation after 0.180; chart warmth shift 0.055; chart clip high before pct 0.063; chart clip high after pct 0.487; chart clip low before pct 0.095; chart clip low after pct 0.109; chart highlight detail kept pct 99.30; chart shadow detail kept pct 143; chart ramp step before 1.00; chart ramp step after 1.28; chart skin hue drift deg 0.079; astronaut change rmse 8.51; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 73.36; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 2.98; astronaut clip high before pct 0.861; astronaut clip high after pct 1.27; astronaut clip low before pct 12.36; astronaut clip low after pct 11.27; astronaut skin hue drift deg 0.237; coffee change rmse 10.11; coffee mean luma before 98.31; coffee mean luma after 104; coffee contrast before 58.28; coffee contrast after 54.88; coffee saturation before 0.727; coffee saturation after 0.720; coffee warmth shift 9.15; coffee clip high before pct 0.270; coffee clip high after pct 0.676; coffee clip low before pct 0; coffee clip low after pct 0.006; coffee skin hue drift deg 0.066; chelsea change rmse 3.65; chelsea mean luma before 117; chelsea mean luma after 119; chelsea contrast before 32.14; chelsea contrast after 30.11; chelsea saturation before 0.432; chelsea saturation after 0.430; chelsea warmth shift 0.963; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.021; rocket change rmse 14.70; rocket mean luma before 56.39; rocket mean luma after 68.21; rocket contrast before 32.30; rocket contrast after 30.34; rocket saturation before 0.623; rocket saturation after 0.591; rocket warmth shift -10.02; rocket clip high before pct 0.298; rocket clip high after pct 0.367; rocket clip low before pct 0.090; rocket clip low after pct 0.043; rocket skin hue drift deg 2.25; gpu vs reference psnr db 93.34; memory java mb 50.18; memory java change mb -19.19; memory native mb 314; memory native change mb -0.016; screen frames 99; screen dropped frames 9; screen longest frame ms 50.00
- **Remark:** Settings: Shadows 50, Noise reduction 60, Colour noise 60, Sharpening 40
- **Pictures:** images/DEV-MIX-05_results.png (1109 x 160 px, 306 KB)

#### DEV-MIX-06: Combined edit: Black and white

- **Status:** Pass, 2022 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:13
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Black & white 1; Contrast 30; Red 30; Blue -30
- **Steps:** 1. Set Black & white 1, Contrast 30, Red 30, Blue -30 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Black and white: 5 of 5 pictures fine (chart: change 33.5, brightness 125 to 128, contrast 74 to 78, saturation 0.18 to 0.00)
- **Timings:** render chart 248 ms; render astronaut 438 ms; render coffee 271 ms; render chelsea 222 ms; render rocket 276 ms
- **Measured:** chart change rmse 33.52; chart mean luma before 125; chart mean luma after 128; chart contrast before 73.52; chart contrast after 78.48; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.086; chart clip low before pct 0.095; chart clip low after pct 0.124; chart highlight detail kept pct 79.25; chart shadow detail kept pct 75.31; chart ramp step before 1.00; chart ramp step after 1.45; astronaut change rmse 34.68; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 79.55; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.729; astronaut clip low before pct 12.36; astronaut clip low after pct 13.00; coffee change rmse 51.09; coffee mean luma before 98.31; coffee mean luma after 110; coffee contrast before 58.28; coffee contrast after 60.20; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.049; coffee clip low before pct 0; coffee clip low after pct 0.002; chelsea change rmse 27.81; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 36.63; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 26.37; rocket mean luma before 56.39; rocket mean luma after 51.20; rocket contrast before 32.30; rocket contrast after 34.25; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.015; rocket clip low before pct 0.090; rocket clip low after pct 0.148; gpu vs reference psnr db 56.61; memory java mb 54.75; memory java change mb 4.50; memory native mb 314; memory native change mb 0.001; screen frames 90; screen dropped frames 6; screen longest frame ms 50.00
- **Remark:** Settings: Black & white 1, Contrast 30, Red 30, Blue -30
- **Pictures:** images/DEV-MIX-06_results.png (1109 x 160 px, 184 KB)

#### DEV-MIX-07: Combined edit: Strong (stress)

- **Status:** Warning, 2311 ms
- **Area:** Editor sliders
- **Started:** 2026-12-25 14:34:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure 2; Contrast 100; Saturation 100; Clarity 100; Dehaze 100
- **Steps:** 1. Set Exposure 2, Contrast 100, Saturation 100, Clarity 100, Dehaze 100 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Strong (stress): 0 of 5 pictures fine (chart: change 58.6, brightness 125 to 170, contrast 74 to 94, saturation 0.18 to 0.18)
- **Timings:** render chart 236 ms; render astronaut 423 ms; render coffee 286 ms; render chelsea 238 ms; render rocket 284 ms
- **Measured:** chart change rmse 58.60; chart mean luma before 125; chart mean luma after 170; chart contrast before 73.52; chart contrast after 93.94; chart saturation before 0.183; chart saturation after 0.180; chart warmth shift 7.96; chart clip high before pct 0.063; chart clip high after pct 54.66; chart clip low before pct 0.095; chart clip low after pct 5.00; chart highlight detail kept pct 0.000; chart shadow detail kept pct 73.78; chart ramp step before 1.00; chart ramp step after 10.72; chart skin hue drift deg 0.455; astronaut change rmse 58.39; astronaut mean luma before 113; astronaut mean luma after 157; astronaut contrast before 75.37; astronaut contrast after 97.02; astronaut saturation before 0.357; astronaut saturation after 0.334; astronaut warmth shift 2.99; astronaut clip high before pct 0.861; astronaut clip high after pct 63.29; astronaut clip low before pct 12.36; astronaut clip low after pct 13.81; astronaut skin hue drift deg 0.903; coffee change rmse 60.97; coffee mean luma before 98.31; coffee mean luma after 145; coffee contrast before 58.28; coffee contrast after 71.97; coffee saturation before 0.727; coffee saturation after 0.600; coffee warmth shift 6.19; coffee clip high before pct 0.270; coffee clip high after pct 76.06; coffee clip low before pct 0; coffee clip low after pct 0.066; coffee skin hue drift deg 2.14; chelsea change rmse 80.55; chelsea mean luma before 117; chelsea mean luma after 194; chelsea contrast before 32.14; chelsea contrast after 41.60; chelsea saturation before 0.432; chelsea saturation after 0.431; chelsea warmth shift 39.54; chelsea clip high before pct 0; chelsea clip high after pct 85.65; chelsea clip low before pct 0; chelsea clip low after pct 0.016; chelsea skin hue drift deg 0.208; rocket change rmse 54.93; rocket mean luma before 56.39; rocket mean luma after 82.82; rocket contrast before 32.30; rocket contrast after 59.69; rocket saturation before 0.623; rocket saturation after 0.802; rocket warmth shift -53.49; rocket clip high before pct 0.298; rocket clip high after pct 19.87; rocket clip low before pct 0.090; rocket clip low after pct 0.313; rocket skin hue drift deg 1.15; gpu vs reference psnr db 87.90; memory java mb 45.28; memory java change mb -9.51; memory native mb 314; memory native change mb 0.003; screen frames 91; screen dropped frames 10; screen longest frame ms 66.67
- **Problem:** chart: Brightness jumps by 45 levels
- **Problem:** chart: 50.1% more of the picture is blown to white
- **Problem:** chart: Highlight detail drops to 0%
- **Problem:** chart: Banding on the smooth ramp: steps of 10.7 levels
- **Problem:** astronaut: Brightness jumps by 44 levels
- **Problem:** astronaut: 62.4% more of the picture is blown to white
- **Problem:** coffee: Brightness jumps by 47 levels
- **Problem:** coffee: 75.8% more of the picture is blown to white
- **Problem:** chelsea: Brightness jumps by 77 levels
- **Problem:** chelsea: 85.7% more of the picture is blown to white
- **Problem:** rocket: 19.6% more of the picture is blown to white
- **Remark:** Settings: Exposure 2, Contrast 100, Saturation 100, Clarity 100, Dehaze 100
- **Pictures:** images/DEV-MIX-07_results.png (1109 x 160 px, 312 KB)

### Editor tools

#### TOOL-01: Tool Exposure

- **Status:** Pass, 743 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:17
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Exposure; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Exposure at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter overall
- **Actual:** Exposure works: brighter overall, 53.72 at the low end to 198.59 at the high end
- **Timings:** render low 457 ms; render mid 118 ms; render high 123 ms
- **Measured:** measure low 53.72; measure mid 167; measure high 199; rmse low vs source 80.20; rmse high vs source 86.94; mean luma source 125; mean luma mid 167; clip high mid pct 37.77; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 1.37; memory java mb 62.62; memory java change mb 17.28; memory native mb 311; memory native change mb -2.96; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** At the high end 64% of the picture is clipped white
- **Remark:** Ran on the editor in 45 ms
- **Pictures:** images/TOOL-01_low_mid_high.png (647 x 160 px, 55 KB)

#### TOOL-02: Tool Exposure (painted)

- **Status:** Pass, 342 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Exposure; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Exposure over the left half of the chart 3. Apply Exposure at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Exposure changes only the painted half
- **Actual:** Exposure painted at 100: change 87.5 inside, 0.00 outside
- **Timings:** render 252 ms
- **Measured:** change inside 87.54; change outside 0; render ms 111; memory java mb 47.84; memory java change mb -14.82; memory native mb 309; memory native change mb -1.33; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 111 ms
- **Pictures:** images/TOOL-02_before_after.png (430 x 160 px, 29 KB)

#### TOOL-03: Tool Brightness

- **Status:** Pass, 601 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Brightness; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Brightness at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter overall
- **Actual:** Brightness works: brighter overall, 77.23 at the low end to 173.76 at the high end
- **Timings:** render low 254 ms; render mid 155 ms; render high 145 ms
- **Measured:** measure low 77.23; measure mid 150; measure high 174; rmse low vs source 53.26; rmse high vs source 53.01; mean luma source 125; mean luma mid 150; clip high mid pct 3.21; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.153; memory java mb 34.63; memory java change mb -13.24; memory native mb 309; memory native change mb -0.019; screen frames 33; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 68 ms
- **Pictures:** images/TOOL-03_low_mid_high.png (647 x 160 px, 54 KB)

#### TOOL-04: Tool Brightness (painted)

- **Status:** Pass, 236 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:19
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Brightness; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Brightness over the left half of the chart 3. Apply Brightness at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Brightness changes only the painted half
- **Actual:** Brightness painted at 100: change 51.7 inside, 0.00 outside
- **Timings:** render 204 ms
- **Measured:** change inside 51.74; change outside 0; render ms 77; memory java mb 43.94; memory java change mb 9.28; memory native mb 310; memory native change mb 0.459; screen frames 11; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 77 ms
- **Pictures:** images/TOOL-04_before_after.png (430 x 160 px, 29 KB)

#### TOOL-05: Tool Contrast

- **Status:** Pass, 567 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:19
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contrast; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Contrast at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more contrast
- **Actual:** Contrast works: more contrast, 40.55 at the low end to 88.78 at the high end
- **Timings:** render low 220 ms; render mid 151 ms; render high 149 ms
- **Measured:** measure low 40.55; measure mid 80.89; measure high 88.78; rmse low vs source 33.13; rmse high vs source 19.35; mean luma source 125; mean luma mid 126; clip high mid pct 0; clip low mid pct 0.190; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.137; memory java mb 36.09; memory java change mb -7.89; memory native mb 309; memory native change mb -0.439; screen frames 32; screen dropped frames 0; screen longest frame ms 16.68
- **Remark:** Ran on the editor in 72 ms
- **Pictures:** images/TOOL-05_low_mid_high.png (647 x 160 px, 58 KB)

#### TOOL-06: Tool Contrast (painted)

- **Status:** Pass, 260 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contrast; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Contrast over the left half of the chart 3. Apply Contrast at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Contrast changes only the painted half
- **Actual:** Contrast painted at 100: change 22.8 inside, 0.00 outside
- **Timings:** render 228 ms
- **Measured:** change inside 22.79; change outside 0; render ms 79; memory java mb 45.40; memory java change mb 9.28; memory native mb 310; memory native change mb 0.459; screen frames 13; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 79 ms
- **Pictures:** images/TOOL-06_before_after.png (430 x 160 px, 29 KB)

#### TOOL-07: Tool Highlights

- **Status:** Pass, 770 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Highlights; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Highlights at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Highlights works: brighter in its tones, 142.84 at the low end to 244.87 at the high end
- **Timings:** render low 315 ms; render mid 208 ms; render high 206 ms
- **Measured:** measure low 143; measure mid 235; measure high 245; rmse low vs source 41.44; rmse high vs source 17.71; mean luma source 125; mean luma mid 131; clip high mid pct 10.20; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.86; skin hue drift mid deg 0.084; memory java mb 61.83; memory java change mb 16.40; memory native mb 309; memory native change mb -0.456; screen frames 43; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 130 ms
- **Pictures:** images/TOOL-07_low_mid_high.png (647 x 160 px, 59 KB)

#### TOOL-08: Tool Highlights (painted)

- **Status:** Pass, 293 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:21
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Highlights; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Highlights over the left half of the chart 3. Apply Highlights at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Highlights changes only the painted half
- **Actual:** Highlights painted at 100: change 23.4 inside, 0.00 outside
- **Timings:** render 261 ms
- **Measured:** change inside 23.36; change outside 0; render ms 118; memory java mb 46.38; memory java change mb -15.49; memory native mb 309; memory native change mb -0.016; screen frames 16; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 118 ms
- **Pictures:** images/TOOL-08_before_after.png (430 x 160 px, 28 KB)

#### TOOL-09: Tool Shadows

- **Status:** Pass, 753 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:21
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Shadows; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Shadows at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Shadows works: brighter in its tones, 22.57 at the low end to 57.02 at the high end
- **Timings:** render low 291 ms; render mid 201 ms; render high 221 ms
- **Measured:** measure low 22.57; measure mid 44.07; measure high 57.02; rmse low vs source 7.32; rmse high vs source 14.04; mean luma source 125; mean luma mid 128; clip high mid pct 0; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2; skin hue drift mid deg 0.001; memory java mb 52.49; memory java change mb 6.08; memory native mb 309; memory native change mb 0.000; screen frames 42; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 144 ms
- **Pictures:** images/TOOL-09_low_mid_high.png (647 x 160 px, 50 KB)

#### TOOL-10: Tool Shadows (painted)

- **Status:** Pass, 276 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:22
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Shadows; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Shadows over the left half of the chart 3. Apply Shadows at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Shadows changes only the painted half
- **Actual:** Shadows painted at 100: change 15.4 inside, 0.00 outside
- **Timings:** render 239 ms
- **Measured:** change inside 15.41; change outside 0; render ms 109; memory java mb 42.72; memory java change mb -9.81; memory native mb 309; memory native change mb 0.022; screen frames 15; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 109 ms
- **Pictures:** images/TOOL-10_before_after.png (430 x 160 px, 28 KB)

#### TOOL-11: Tool Whites

- **Status:** Pass, 540 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:22
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whites; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Whites at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Whites works: brighter in its tones, 180.43 at the low end to 251.21 at the high end
- **Timings:** render low 204 ms; render mid 156 ms; render high 134 ms
- **Measured:** measure low 180; measure mid 244; measure high 251; rmse low vs source 23.26; rmse high vs source 15.56; mean luma source 125; mean luma mid 130; clip high mid pct 10.20; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.249; memory java mb 34.64; memory java change mb -8.11; memory native mb 309; memory native change mb -0.019; screen frames 29; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 56 ms
- **Pictures:** images/TOOL-11_low_mid_high.png (647 x 160 px, 52 KB)

#### TOOL-12: Tool Whites (painted)

- **Status:** Pass, 222 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whites; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Whites over the left half of the chart 3. Apply Whites at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Whites changes only the painted half
- **Actual:** Whites painted at 100: change 21.0 inside, 0.00 outside
- **Timings:** render 190 ms
- **Measured:** change inside 20.98; change outside 0; render ms 69; memory java mb 43.96; memory java change mb 9.28; memory native mb 310; memory native change mb 0.459; screen frames 12; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 69 ms
- **Pictures:** images/TOOL-12_before_after.png (430 x 160 px, 26 KB)

#### TOOL-13: Tool Blacks

- **Status:** Pass, 519 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Blacks; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Blacks at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Blacks works: brighter in its tones, 12.32 at the low end to 48.85 at the high end
- **Timings:** render low 212 ms; render mid 137 ms; render high 129 ms
- **Measured:** measure low 12.32; measure mid 39.10; measure high 48.85; rmse low vs source 10.24; rmse high vs source 10.53; mean luma source 125; mean luma mid 127; clip high mid pct 0; clip low mid pct 0; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.108; memory java mb 36.10; memory java change mb -7.89; memory native mb 309; memory native change mb -0.439; screen frames 29; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 52 ms
- **Pictures:** images/TOOL-13_low_mid_high.png (647 x 160 px, 40 KB)

#### TOOL-14: Tool Blacks (painted)

- **Status:** Pass, 236 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Blacks; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Blacks over the left half of the chart 3. Apply Blacks at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Blacks changes only the painted half
- **Actual:** Blacks painted at 100: change 8.1 inside, 0.00 outside
- **Timings:** render 205 ms
- **Measured:** change inside 8.08; change outside 0; render ms 65; memory java mb 45.41; memory java change mb 9.28; memory native mb 310; memory native change mb 0.459; screen frames 13; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 65 ms
- **Pictures:** images/TOOL-14_before_after.png (430 x 160 px, 26 KB)

#### TOOL-15: Tool Temperature

- **Status:** Pass, 466 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:24
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Temperature; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Temperature at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets warmer (more red than blue)
- **Actual:** Temperature works: warmer (more red than blue), -22.66 at the low end to 44.10 at the high end
- **Timings:** render low 190 ms; render mid 110 ms; render high 126 ms
- **Measured:** measure low -22.66; measure mid 27.62; measure high 44.10; rmse low vs source 17.03; rmse high vs source 17.25; mean luma source 125; mean luma mid 124; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21; memory java mb 34.47; memory java change mb -10.97; memory native mb 311; memory native change mb 1.34; screen frames 25; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 33 ms
- **Pictures:** images/TOOL-15_low_mid_high.png (647 x 160 px, 54 KB)

#### TOOL-16: Tool Temperature (painted)

- **Status:** Pass, 218 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:24
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Temperature; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Temperature over the left half of the chart 3. Apply Temperature at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Temperature changes only the painted half
- **Actual:** Temperature painted at 100: change 16.3 inside, 0.00 outside
- **Timings:** render 185 ms
- **Measured:** change inside 16.32; change outside 0; render ms 57; memory java mb 43.85; memory java change mb 9.28; memory native mb 310; memory native change mb 0.458; screen frames 12; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 57 ms
- **Pictures:** images/TOOL-16_before_after.png (430 x 160 px, 29 KB)

#### TOOL-17: Tool Tint

- **Status:** Pass, 437 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:24
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Tint; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Tint at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more magenta, less green
- **Actual:** Tint works: more magenta, less green, -31.59 at the low end to 18.84 at the high end
- **Timings:** render low 174 ms; render mid 109 ms; render high 112 ms
- **Measured:** measure low -31.59; measure mid 6.91; measure high 18.84; rmse low vs source 19.69; rmse high vs source 16.63; mean luma source 125; mean luma mid 124; clip high mid pct 4.85; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21; memory java mb 36.28; memory java change mb -7.61; memory native mb 309; memory native change mb -0.439; screen frames 25; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 34 ms
- **Pictures:** images/TOOL-17_low_mid_high.png (647 x 160 px, 56 KB)

#### TOOL-18: Tool Tint (painted)

- **Status:** Pass, 219 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:25
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Tint; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Tint over the left half of the chart 3. Apply Tint at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Tint changes only the painted half
- **Actual:** Tint painted at 100: change 16.0 inside, 0.00 outside
- **Timings:** render 187 ms
- **Measured:** change inside 15.97; change outside 0; render ms 58; memory java mb 45.59; memory java change mb 9.28; memory native mb 310; memory native change mb 0.459; screen frames 11; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 58 ms
- **Pictures:** images/TOOL-18_before_after.png (430 x 160 px, 29 KB)

#### TOOL-19: Tool Vibrance

- **Status:** Pass, 671 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:25
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vibrance; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Vibrance at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets stronger colours
- **Actual:** Vibrance works: stronger colours, 0.03 at the low end to 0.29 at the high end
- **Timings:** render low 255 ms; render mid 184 ms; render high 197 ms
- **Measured:** measure low 0.032; measure mid 0.235; measure high 0.286; rmse low vs source 26.50; rmse high vs source 19.50; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 42.98; memory java change mb -2.64; memory native mb 309; memory native change mb -0.473; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 112 ms
- **Pictures:** images/TOOL-19_low_mid_high.png (647 x 160 px, 55 KB)

#### TOOL-20: Tool Vibrance (painted)

- **Status:** Pass, 253 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:26
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vibrance; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Vibrance over the left half of the chart 3. Apply Vibrance at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Vibrance changes only the painted half
- **Actual:** Vibrance painted at 100: change 13.6 inside, 0.00 outside
- **Timings:** render 223 ms
- **Measured:** change inside 13.56; change outside 0; render ms 95; memory java mb 52.27; memory java change mb 9.25; memory native mb 310; memory native change mb 0.459; screen frames 14; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 95 ms
- **Pictures:** images/TOOL-20_before_after.png (430 x 160 px, 27 KB)

#### TOOL-21: Tool Saturation

- **Status:** Pass, 508 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:26
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Saturation; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Saturation at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets stronger colours
- **Actual:** Saturation works: stronger colours, 0.00 at the low end to 0.31 at the high end
- **Timings:** render low 196 ms; render mid 140 ms; render high 137 ms
- **Measured:** measure low 0; measure mid 0.272; measure high 0.310; rmse low vs source 30.50; rmse high vs source 22.72; mean luma source 125; mean luma mid 122; clip high mid pct 1.67; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 46.27; memory java change mb -6.00; memory native mb 310; memory native change mb 0.008; screen frames 29; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 61 ms
- **Pictures:** images/TOOL-21_low_mid_high.png (647 x 160 px, 51 KB)

#### TOOL-22: Tool Saturation (painted)

- **Status:** Pass, 225 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:26
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Saturation; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Saturation over the left half of the chart 3. Apply Saturation at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Saturation changes only the painted half
- **Actual:** Saturation painted at 100: change 21.1 inside, 0.00 outside
- **Timings:** render 195 ms
- **Measured:** change inside 21.13; change outside 0; render ms 70; memory java mb 55.52; memory java change mb 9.22; memory native mb 310; memory native change mb 0.459; screen frames 13; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 70 ms
- **Pictures:** images/TOOL-22_before_after.png (430 x 160 px, 27 KB)

#### TOOL-23: Tool Texture

- **Status:** Pass, 711 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Texture; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Texture at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Texture works: more fine detail, 86.16 at the low end to 116.91 at the high end
- **Timings:** render low 362 ms; render mid 155 ms; render high 153 ms
- **Measured:** measure low 86.16; measure mid 114; measure high 117; rmse low vs source 2.14; rmse high vs source 11.46; mean luma source 125; mean luma mid 127; clip high mid pct 0.445; clip low mid pct 0.096; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.016; memory java mb 55.52; memory java change mb -0.029; memory native mb 310; memory native change mb -0.034; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 76 ms
- **Pictures:** images/TOOL-23_low_mid_high.png (647 x 160 px, 63 KB)

#### TOOL-24: Tool Texture (painted)

- **Status:** Pass, 244 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Texture; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Texture over the left half of the chart 3. Apply Texture at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Texture changes only the painted half
- **Actual:** Texture painted at 100: change 17.9 inside, 0.00 outside
- **Timings:** render 208 ms
- **Measured:** change inside 17.94; change outside 0; render ms 85; memory java mb 43.55; memory java change mb -12.00; memory native mb 309; memory native change mb -0.875; screen frames 12; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 85 ms
- **Pictures:** images/TOOL-24_before_after.png (430 x 160 px, 30 KB)

#### TOOL-25: Tool Clarity

- **Status:** Pass, 775 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:28
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Clarity; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Clarity at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Clarity works: more fine detail, 86.24 at the low end to 90.08 at the high end
- **Timings:** render low 306 ms; render mid 213 ms; render high 217 ms
- **Measured:** measure low 86.24; measure mid 88.90; measure high 90.08; rmse low vs source 1.75; rmse high vs source 1.76; mean luma source 125; mean luma mid 125; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.011; memory java mb 61.52; memory java change mb 17.97; memory native mb 309; memory native change mb 0.000; screen frames 44; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 140 ms
- **Pictures:** images/TOOL-25_low_mid_high.png (647 x 160 px, 58 KB)

#### TOOL-26: Tool Clarity (painted)

- **Status:** Pass, 301 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:28
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Clarity; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Clarity over the left half of the chart 3. Apply Clarity at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Clarity changes only the painted half
- **Actual:** Clarity painted at 100: change 1.6 inside, 0.00 outside
- **Timings:** render 271 ms
- **Measured:** change inside 1.55; change outside 0; render ms 142; memory java mb 45.73; memory java change mb -15.82; memory native mb 309; memory native change mb -0.015; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 142 ms
- **Pictures:** images/TOOL-26_before_after.png (430 x 160 px, 28 KB)

#### TOOL-27: Tool Dehaze

- **Status:** Pass, 591 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:29
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dehaze; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Dehaze at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more contrast
- **Actual:** Dehaze works: more contrast, 59.59 at the low end to 73.28 at the high end
- **Timings:** render low 233 ms; render mid 148 ms; render high 157 ms
- **Measured:** measure low 59.59; measure mid 75.47; measure high 73.28; rmse low vs source 36.55; rmse high vs source 59.37; mean luma source 125; mean luma mid 108; clip high mid pct 0.063; clip low mid pct 1.88; ramp step source 1.00; ramp step mid 1.79; skin hue drift mid deg 0.012; memory java mb 34.67; memory java change mb -11.10; memory native mb 309; memory native change mb 0.001; screen frames 32; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 70 ms
- **Pictures:** images/TOOL-27_low_mid_high.png (647 x 160 px, 72 KB)

#### TOOL-28: Tool Dehaze (painted)

- **Status:** Pass, 290 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:29
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dehaze; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Dehaze over the left half of the chart 3. Apply Dehaze at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Dehaze changes only the painted half
- **Actual:** Dehaze painted at 100: change 41.4 inside, 0.00 outside
- **Timings:** render 258 ms
- **Measured:** change inside 41.41; change outside 0; render ms 127; memory java mb 50.43; memory java change mb 15.74; memory native mb 309; memory native change mb 0.021; screen frames 15; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 127 ms
- **Pictures:** images/TOOL-28_before_after.png (430 x 160 px, 34 KB)

#### TOOL-29: Tool Sharpen

- **Status:** Pass, 562 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:30
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Sharpen; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Sharpen at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Sharpen works: more fine detail, 88.10 at the low end to 144.52 at the high end
- **Timings:** render low 142 ms; render mid 248 ms; render high 122 ms
- **Measured:** measure low 88.10; measure mid 142; measure high 145; rmse low vs source 0; rmse high vs source 14.88; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0; memory java mb 34.67; memory java change mb -15.80; memory native mb 309; memory native change mb -0.018; screen frames 31; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 45 ms
- **Pictures:** images/TOOL-29_low_mid_high.png (647 x 160 px, 63 KB)

#### TOOL-30: Tool Sharpen (painted)

- **Status:** Pass, 232 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:30
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Sharpen; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Sharpen over the left half of the chart 3. Apply Sharpen at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Sharpen changes only the painted half
- **Actual:** Sharpen painted at 60: change 22.7 inside, 0.00 outside
- **Timings:** render 201 ms
- **Measured:** change inside 22.68; change outside 0; render ms 66; memory java mb 46.80; memory java change mb 12.10; memory native mb 310; memory native change mb 0.459; screen frames 13; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 66 ms
- **Pictures:** images/TOOL-30_before_after.png (430 x 160 px, 30 KB)

#### TOOL-31: Tool Noise

- **Status:** Pass, 401 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:30
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Noise; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Noise at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets less noise in the noisy patch
- **Actual:** Noise works: less noise in the noisy patch, -8.15 at the low end to -3.92 at the high end
- **Timings:** render low 134 ms; render mid 113 ms; render high 113 ms
- **Measured:** measure low -8.15; measure mid -6.73; measure high -3.92; rmse low vs source 0; rmse high vs source 2.28; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.093; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0; memory java mb 51.50; memory java change mb 4.67; memory native mb 310; memory native change mb 0.011; screen frames 22; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 27 ms
- **Pictures:** images/TOOL-31_low_mid_high.png (647 x 160 px, 54 KB)

#### TOOL-32: Tool Noise (painted)

- **Status:** Pass, 329 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:31
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Noise; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Noise over the left half of the chart 3. Apply Noise at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Noise changes only the painted half
- **Actual:** Noise painted at 60: change 1.3 inside, 0.00 outside
- **Timings:** render 194 ms
- **Measured:** change inside 1.35; change outside 0; render ms 67; memory java mb 42.74; memory java change mb -8.79; memory native mb 309; memory native change mb -0.465; screen frames 11; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 67 ms
- **Pictures:** images/TOOL-32_before_after.png (430 x 160 px, 79 KB)

#### TOOL-33: Tool Colour noise

- **Status:** Pass, 446 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:31
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Colour noise; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Colour noise at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets less colour noise in the noisy patch
- **Actual:** Colour noise works: less colour noise in the noisy patch, -5.22 at the low end to -1.33 at the high end
- **Timings:** render low 120 ms; render mid 153 ms; render high 129 ms
- **Measured:** measure low -5.22; measure mid -3.00; measure high -1.33; rmse low vs source 0; rmse high vs source 1.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.042; memory java mb 35.54; memory java change mb -7.24; memory native mb 309; memory native change mb 0.002; screen frames 24; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 52 ms
- **Pictures:** images/TOOL-33_low_mid_high.png (647 x 160 px, 52 KB)

#### TOOL-34: Tool Colour noise (painted)

- **Status:** Pass, 335 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:32
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Colour noise; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Colour noise over the left half of the chart 3. Apply Colour noise at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Colour noise changes only the painted half
- **Actual:** Colour noise painted at 60: change 6.3 inside, 0.00 outside
- **Timings:** render 195 ms
- **Measured:** change inside 6.32; change outside 0; render ms 70; memory java mb 54.75; memory java change mb 19.18; memory native mb 310; memory native change mb 0.459; screen frames 13; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 70 ms
- **Pictures:** images/TOOL-34_before_after.png (430 x 160 px, 123 KB)

#### TOOL-35: Tool Vignette

- **Status:** Pass, 636 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:32
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vignette; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Vignette at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets lighter corners
- **Actual:** Vignette works: lighter corners, 62.81 at the low end to 112.44 at the high end
- **Timings:** render low 301 ms; render mid 149 ms; render high 142 ms
- **Measured:** measure low 62.81; measure mid 106; measure high 112; rmse low vs source 20.06; rmse high vs source 11.91; mean luma source 125; mean luma mid 128; clip high mid pct 1.22; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.31; skin hue drift mid deg 0.004; memory java mb 50.66; memory java change mb -4.09; memory native mb 310; memory native change mb 0.458; screen frames 37; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 63 ms
- **Pictures:** images/TOOL-35_low_mid_high.png (647 x 160 px, 65 KB)

#### TOOL-36: Tool Grain

- **Status:** Pass, 459 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Grain; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Grain at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more grain on the flat grey patch
- **Actual:** Grain works: more grain on the flat grey patch, 0.00 at the low end to 4.51 at the high end
- **Timings:** render low 138 ms; render mid 138 ms; render high 136 ms
- **Measured:** measure low 0; measure mid 2.28; measure high 4.51; rmse low vs source 0; rmse high vs source 3.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.149; clip low mid pct 0.086; ramp step source 1.00; ramp step mid 2.14; skin hue drift mid deg 0.000; memory java mb 41.83; memory java change mb -8.87; memory native mb 309; memory native change mb -0.913; screen frames 24; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 57 ms
- **Pictures:** images/TOOL-36_low_mid_high.png (647 x 160 px, 98 KB)

#### TOOL-37: Tool Defringe

- **Status:** Pass, 432 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Defringe; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Defringe at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Defringe changed the chart (change 3.82)
- **Timings:** render low 128 ms; render mid 158 ms; render high 110 ms
- **Measured:** measure low 0; measure mid 1.91; measure high 3.82; rmse low vs source 0; rmse high vs source 3.82; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 44.55; memory java change mb 2.69; memory native mb 309; memory native change mb 0.015; screen frames 23; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 32 ms
- **Pictures:** images/TOOL-37_low_mid_high.png (647 x 160 px, 23 KB)

#### TOOL-38: Tool Defringe (painted)

- **Status:** Pass, 282 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Defringe; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Defringe over the left half of the chart 3. Apply Defringe at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Defringe changes only the painted half
- **Actual:** Defringe painted at 60: change 23.5 inside, 0.00 outside
- **Timings:** render 187 ms
- **Measured:** change inside 23.54; change outside 0; render ms 65; memory java mb 46.30; memory java change mb 11.79; memory native mb 310; memory native change mb 0.450; screen frames 10; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 65 ms
- **Pictures:** images/TOOL-38_before_after.png (430 x 160 px, 21 KB)

#### TOOL-39: Tool Halation

- **Status:** Pass, 464 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Halation; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Halation at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Halation changed the chart (change 7.45)
- **Timings:** render low 122 ms; render mid 158 ms; render high 151 ms
- **Measured:** measure low 0; measure mid 4.61; measure high 7.45; rmse low vs source 0; rmse high vs source 7.45; mean luma source 125; mean luma mid 126; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21; memory java mb 56.90; memory java change mb 10.57; memory native mb 309; memory native change mb -0.449; screen frames 26; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 73 ms
- **Pictures:** images/TOOL-39_low_mid_high.png (647 x 160 px, 26 KB)

#### TOOL-40: Tool Moiré

- **Status:** Pass, 402 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Moiré; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Moiré at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Moiré changed the chart (change 3.44)
- **Timings:** render low 139 ms; render mid 108 ms; render high 107 ms
- **Measured:** measure low 0; measure mid 1.79; measure high 3.44; rmse low vs source 0; rmse high vs source 3.44; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 43.55; memory java change mb -13.38; memory native mb 309; memory native change mb 0.006; screen frames 22; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 30 ms
- **Pictures:** images/TOOL-40_low_mid_high.png (647 x 160 px, 34 KB)

#### TOOL-41: Tool Moiré (painted)

- **Status:** Pass, 255 ms
- **Area:** Editor tools
- **Started:** 2026-12-25 14:34:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Moiré; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Moiré over the left half of the chart 3. Apply Moiré at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Moiré changes only the painted half
- **Actual:** Moiré painted at 60: change 1.5 inside, 0.00 outside
- **Timings:** render 223 ms
- **Measured:** change inside 1.50; change outside 0; render ms 57; memory java mb 48.06; memory java change mb 13.52; memory native mb 310; memory native change mb 0.448; screen frames 12; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 57 ms
- **Pictures:** images/TOOL-41_before_after.png (430 x 160 px, 23 KB)

### Portrait tools

#### POR-01: Smooth (Auto)

- **Status:** Pass, 617 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Smooth; kind portrait; mode Auto; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Smooth at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Smooth changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Smooth at 55 on 1 face(s): change 2.8 where it worked (3.7% of the photo), background 0.00
- **Timings:** render 515 ms
- **Measured:** change 2.84; change whole photo 0.547; worked area pct 3.70; background change 0; faces 1; render ms 248; memory java mb 46.65; memory java change mb -1.44; memory native mb 310; memory native change mb 0.290; screen frames 32; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 248 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-01_before_after.png (324 x 160 px, 57 KB)

#### POR-02: Smooth (Manual)

- **Status:** Pass, 399 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Smooth; kind portrait; mode Manual; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Smooth at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Smooth changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Smooth painted at 60: change 6.3 inside, 0.00 outside
- **Timings:** render 331 ms
- **Measured:** change inside 6.27; change outside 0; render ms 50; memory java mb 41.41; memory java change mb -5.28; memory native mb 310; memory native change mb -0.018; screen frames 17; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Ran on the editor in 50 ms
- **Pictures:** images/POR-02_before_after.png (324 x 160 px, 56 KB)

#### POR-03: Acne (Auto)

- **Status:** Fail, 518 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Acne; kind portrait; mode Auto; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Acne at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Acne changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Acne at 70 on 1 face(s): change 0.0 where it worked (0.0% of the photo), background 0.00
- **Timings:** render 483 ms
- **Measured:** change 0; change whole photo 0; worked area pct 0; background change 0; faces 1; render ms 196; memory java mb 40.17; memory java change mb -1.28; memory native mb 310; memory native change mb 0.004; screen frames 30; screen dropped frames 0; screen longest frame ms 16.68
- **Problem:** The face hardly changed (RMSE 0.00 where it worked)
- **Remark:** Ran on the editor in 196 ms
- **Remark:** 1 of 1 faces, No spots found on this face
- **Pictures:** images/POR-03_before_after.png (324 x 160 px, 55 KB)

#### POR-04: Acne (Manual)

- **Status:** Fail, 403 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Acne; kind portrait; mode Manual; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Acne at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Acne changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Acne painted at 70: change 0.0 inside, 0.00 outside
- **Timings:** render 346 ms
- **Measured:** change inside 0; change outside 0; render ms 74; memory java mb 41.03; memory java change mb 0.827; memory native mb 310; memory native change mb 0.001; screen frames 22; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** The painted area hardly changed (RMSE 0.00)
- **Remark:** Ran on the editor in 74 ms
- **Pictures:** images/POR-04_before_after.png (324 x 160 px, 55 KB)

#### POR-05: Skin tone (Auto)

- **Status:** Pass, 432 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Skin tone; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Skin tone at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Skin tone changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Skin tone at 50 on 1 face(s): change 1.5 where it worked (3.1% of the photo), background 0.00
- **Timings:** render 399 ms
- **Measured:** change 1.51; change whole photo 0.269; worked area pct 3.08; background change 0; faces 1; render ms 133; memory java mb 37.19; memory java change mb -3.87; memory native mb 310; memory native change mb 0.023; screen frames 25; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 133 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-05_before_after.png (324 x 160 px, 57 KB)

#### POR-06: Skin tone (Manual)

- **Status:** Pass, 352 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Skin tone; kind portrait; mode Manual; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Skin tone at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Skin tone changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Skin tone painted at 60: change 2.3 inside, 0.00 outside
- **Timings:** render 301 ms
- **Measured:** change inside 2.32; change outside 0; render ms 39; memory java mb 34.17; memory java change mb -3.06; memory native mb 311; memory native change mb 1.08; screen frames 18; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 39 ms
- **Pictures:** images/POR-06_before_after.png (324 x 160 px, 56 KB)

#### POR-07: Redness (Auto)

- **Status:** Pass, 386 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Redness; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Redness at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Redness changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Redness at 50 on 1 face(s): change 2.8 where it worked (2.2% of the photo), background 0.00
- **Timings:** render 351 ms
- **Measured:** change 2.78; change whole photo 0.409; worked area pct 2.15; background change 0; faces 1; render ms 67; memory java mb 36.03; memory java change mb 1.86; memory native mb 310; memory native change mb -1.08; screen frames 21; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 67 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-07_before_after.png (324 x 160 px, 56 KB)

#### POR-08: Redness (Manual)

- **Status:** Pass, 336 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Redness; kind portrait; mode Manual; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Redness at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Redness changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Redness painted at 60: change 3.6 inside, 0.00 outside
- **Timings:** render 287 ms
- **Measured:** change inside 3.56; change outside 0; render ms 24; memory java mb 57.76; memory java change mb 21.70; memory native mb 311; memory native change mb 1.09; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 24 ms
- **Pictures:** images/POR-08_before_after.png (324 x 160 px, 55 KB)

#### POR-09: Dark circles (Auto)

- **Status:** Pass, 365 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dark circles; kind portrait; mode Auto; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Dark circles at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Dark circles changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Dark circles at 55 on 1 face(s): change 2.8 where it worked (0.5% of the photo), background 0.00
- **Timings:** render 337 ms
- **Measured:** change 2.81; change whole photo 0.198; worked area pct 0.486; background change 0; faces 1; render ms 59; memory java mb 48.73; memory java change mb -9.07; memory native mb 310; memory native change mb -1.10; screen frames 21; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 59 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-09_before_after.png (324 x 160 px, 56 KB)

#### POR-10: Dark circles (Manual)

- **Status:** Pass, 334 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dark circles; kind portrait; mode Manual; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Dark circles at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Dark circles changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Dark circles painted at 60: change 7.7 inside, 0.00 outside
- **Timings:** render 279 ms
- **Measured:** change inside 7.68; change outside 0; render ms 15; memory java mb 39.59; memory java change mb -9.17; memory native mb 310; memory native change mb 0.019; screen frames 18; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 15 ms
- **Pictures:** images/POR-10_before_after.png (324 x 160 px, 56 KB)

#### POR-11: Whiten (Auto)

- **Status:** Pass, 313 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whiten; kind portrait; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Whiten at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Whiten changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Whiten at 45 on 1 face(s): change 5.5 where it worked (0.2% of the photo), background 0.00
- **Timings:** render 276 ms
- **Measured:** change 5.51; change whole photo 0.224; worked area pct 0.165; background change 0; faces 1; render ms 19; memory java mb 33.92; memory java change mb -5.71; memory native mb 310; memory native change mb -0.016; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 19 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-11_before_after.png (324 x 160 px, 55 KB)

#### POR-12: Whiten (Manual)

- **Status:** Pass, 314 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whiten; kind portrait; mode Manual; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Whiten at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Whiten changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Whiten painted at 60: change 14.0 inside, 0.00 outside
- **Timings:** render 261 ms
- **Measured:** change inside 14.02; change outside 0; render ms 9; memory java mb 50.13; memory java change mb 16.18; memory native mb 311; memory native change mb 1.09; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 9 ms
- **Pictures:** images/POR-12_before_after.png (324 x 160 px, 56 KB)

#### POR-13: Eyes (Auto)

- **Status:** Pass, 332 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eyes; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Eyes at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eyes changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eyes at 40 on 1 face(s): change 1.4 where it worked (0.1% of the photo), background 0.00
- **Timings:** render 297 ms
- **Measured:** change 1.43; change whole photo 0.057; worked area pct 0.144; background change 0; faces 1; render ms 34; memory java mb 38.72; memory java change mb -11.44; memory native mb 310; memory native change mb -1.07; screen frames 18; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 34 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-13_before_after.png (324 x 160 px, 55 KB)

#### POR-14: Eyes (Manual)

- **Status:** Pass, 317 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eyes; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Eyes at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eyes changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eyes painted at 60: change 4.4 inside, 0.00 outside
- **Timings:** render 262 ms
- **Measured:** change inside 4.38; change outside 0; render ms 12; memory java mb 40.68; memory java change mb 1.92; memory native mb 310; memory native change mb -0.016; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 12 ms
- **Pictures:** images/POR-14_before_after.png (324 x 160 px, 56 KB)

#### POR-15: Eye size (Auto)

- **Status:** Pass, 301 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eye size; kind reshape; mode Auto; intensity 30%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Eye size at 30% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eye size changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eye size at 30 on 1 face(s): change 3.6 where it worked (0.3% of the photo), background 0.00
- **Timings:** render 273 ms
- **Measured:** change 3.63; change whole photo 0.215; worked area pct 0.347; background change 0; faces 1; render ms 17; memory java mb 53.15; memory java change mb 12.44; memory native mb 311; memory native change mb 1.09; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 17 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-15_before_after.png (324 x 160 px, 56 KB)

#### POR-16: Slim (Auto)

- **Status:** Pass, 525 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:41
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Slim; kind reshape; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Slim at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Slim changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Slim at 35 on 1 face(s): change 5.5 where it worked (3.8% of the photo), background 0.00
- **Timings:** render 496 ms
- **Measured:** change 5.45; change whole photo 1.07; worked area pct 3.83; background change 0; faces 1; render ms 207; memory java mb 45.99; memory java change mb -7.20; memory native mb 310; memory native change mb -1.07; screen frames 30; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 207 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-16_before_after.png (324 x 160 px, 57 KB)

#### POR-17: Slim (Manual)

- **Status:** Pass, 325 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:41
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Slim; kind reshape; mode Manual; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Slim at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Slim changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Slim painted at 60: change 26.0 inside, 0.00 outside
- **Timings:** render 275 ms
- **Measured:** change inside 25.99; change outside 0; render ms 7; memory java mb 38.49; memory java change mb -7.53; memory native mb 310; memory native change mb 0.003; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 7 ms
- **Pictures:** images/POR-17_before_after.png (324 x 160 px, 56 KB)

#### POR-18: Face light (Auto)

- **Status:** Pass, 382 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:41
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Face light; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Face light at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Face light changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Face light at 40 on 1 face(s): change 6.6 where it worked (4.4% of the photo), background 0.00
- **Timings:** render 352 ms
- **Measured:** change 6.60; change whole photo 1.39; worked area pct 4.38; background change 0; faces 1; render ms 83; memory java mb 52.27; memory java change mb 13.75; memory native mb 311; memory native change mb 1.09; screen frames 22; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 83 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-18_before_after.png (324 x 160 px, 58 KB)

#### POR-19: Face light (Manual)

- **Status:** Pass, 331 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:42
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Face light; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Face light at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Face light changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Face light painted at 60: change 12.0 inside, 0.00 outside
- **Timings:** render 280 ms
- **Measured:** change inside 12.04; change outside 0; render ms 20; memory java mb 47.19; memory java change mb -5.11; memory native mb 310; memory native change mb -1.09; screen frames 17; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 20 ms
- **Pictures:** images/POR-19_before_after.png (324 x 160 px, 56 KB)

#### POR-20: Contour (Auto)

- **Status:** Pass, 355 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:42
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contour; kind portrait; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Contour at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Contour changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Contour at 35 on 1 face(s): change 5.0 where it worked (0.0% of the photo), background 0.00
- **Timings:** render 327 ms
- **Measured:** change 5; change whole photo 0.224; worked area pct 0.000; background change 0; faces 1; render ms 44; memory java mb 46.52; memory java change mb -0.709; memory native mb 310; memory native change mb -0.016; screen frames 20; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 44 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-20_before_after.png (324 x 160 px, 57 KB)

#### POR-21: Retouch (Auto)

- **Status:** Pass, 636 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:43
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Retouch; kind portrait; mode Auto; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Retouch at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Retouch changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Retouch at 70 on 1 face(s): change 3.5 where it worked (3.6% of the photo), background 0.00
- **Timings:** render 607 ms
- **Measured:** change 3.48; change whole photo 0.669; worked area pct 3.64; background change 0; faces 1; render ms 355; memory java mb 53.47; memory java change mb 6.96; memory native mb 310; memory native change mb 0.022; screen frames 38; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 355 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-21_before_after.png (324 x 160 px, 58 KB)

#### POR-22: Makeup (Auto)

- **Status:** Pass, 385 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:43
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Makeup; kind portrait; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Makeup at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Makeup changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Makeup at 45 on 1 face(s): change 1.2 where it worked (1.9% of the photo), background 0.00
- **Timings:** render 356 ms
- **Measured:** change 1.21; change whole photo 0.168; worked area pct 1.87; background change 0; faces 1; render ms 91; memory java mb 46.58; memory java change mb -6.92; memory native mb 310; memory native change mb -0.016; screen frames 20; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 91 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-22_before_after.png (324 x 160 px, 56 KB)

#### POR-23: Teeth fix (Auto)

- **Status:** Pass, 371 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:44
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Teeth fix; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Teeth fix at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Teeth fix changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Teeth fix at 50 on 1 face(s): change 4.7 where it worked (0.1% of the photo), background 0.00
- **Timings:** render 338 ms
- **Measured:** change 4.66; change whole photo 0.171; worked area pct 0.134; background change 0; faces 1; render ms 43; memory java mb 35.85; memory java change mb -10.77; memory native mb 310; memory native change mb 0.022; screen frames 20; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 43 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-23_before_after.png (324 x 160 px, 55 KB)

#### POR-24: Hair (Auto)

- **Status:** Pass, 419 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:44
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Hair; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Hair at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Hair changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Hair at 50 on 1 face(s): change 2.4 where it worked (9.4% of the photo), background 0.00
- **Timings:** render 390 ms
- **Measured:** change 2.42; change whole photo 0.741; worked area pct 9.40; background change 0; faces 1; render ms 124; memory java mb 54.84; memory java change mb 18.96; memory native mb 311; memory native change mb 1.09; screen frames 25; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 124 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-24_before_after.png (324 x 160 px, 58 KB)

#### POR-25: Firm (Auto)

- **Status:** Pass, 398 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:44
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Firm; kind reshape; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Firm at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Firm changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Firm at 40 on 1 face(s): change 3.4 where it worked (1.9% of the photo), background 0.00
- **Timings:** render 370 ms
- **Measured:** change 3.44; change whole photo 0.475; worked area pct 1.90; background change 0; faces 1; render ms 108; memory java mb 55.96; memory java change mb 1.09; memory native mb 310; memory native change mb -1.09; screen frames 23; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 108 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-25_before_after.png (324 x 160 px, 56 KB)

#### POR-26: Chin (Auto)

- **Status:** Pass, 398 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Chin; kind reshape; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Chin at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Chin changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Chin at 45 on 1 face(s): change 11.3 where it worked (2.6% of the photo), background 0.00
- **Timings:** render 370 ms
- **Measured:** change 11.31; change whole photo 1.81; worked area pct 2.56; background change 0; faces 1; render ms 81; memory java mb 50.02; memory java change mb -5.98; memory native mb 310; memory native change mb -0.016; screen frames 23; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 81 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-26_before_after.png (324 x 160 px, 57 KB)

#### POR-27: Nose (Auto)

- **Status:** Pass, 320 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Nose; kind reshape; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Nose at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Nose changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Nose at 35 on 1 face(s): change 2.4 where it worked (0.4% of the photo), background 0.00
- **Timings:** render 283 ms
- **Measured:** change 2.35; change whole photo 0.159; worked area pct 0.449; background change 0; faces 1; render ms 28; memory java mb 35.62; memory java change mb -14.43; memory native mb 310; memory native change mb 0.020; screen frames 18; screen dropped frames 0; screen longest frame ms 16.68
- **Remark:** Ran on the editor in 28 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-27_before_after.png (324 x 160 px, 56 KB)

#### POR-28: Volume (Auto)

- **Status:** Pass, 365 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Volume; kind reshape; mode Auto; intensity 0%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Volume at 0% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Volume changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Volume at 50 on 1 face(s): change 4.4 where it worked (3.4% of the photo), background 0.00
- **Timings:** render 330 ms
- **Measured:** change 4.36; change whole photo 0.805; worked area pct 3.41; background change 0; faces 1; render ms 63; memory java mb 54.42; memory java change mb 18.76; memory native mb 311; memory native change mb 1.09; screen frames 21; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 63 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-28_before_after.png (324 x 160 px, 57 KB)

#### POR-29: Head (Auto)

- **Status:** Pass, 411 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Head; kind reshape; mode Auto; intensity 0%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Head at 0% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Head changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Head at 50 on 1 face(s): change 18.8 where it worked (24.5% of the photo), background 0.00
- **Timings:** render 378 ms
- **Measured:** change 18.82; change whole photo 9.32; worked area pct 24.53; background change 0; faces 1; render ms 95; memory java mb 33.89; memory java change mb -20.56; memory native mb 310; memory native change mb -1.10; screen frames 24; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 95 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-29_before_after.png (324 x 160 px, 68 KB)

#### POR-30: Relight (Auto)

- **Status:** Pass, 494 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Relight; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Relight at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Relight changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Relight at 50 on 1 face(s): change 10.3 where it worked (5.7% of the photo), background 0.00
- **Timings:** render 465 ms
- **Measured:** change 10.30; change whole photo 2.46; worked area pct 5.70; background change 0; faces 1; render ms 208; memory java mb 51.33; memory java change mb 17.41; memory native mb 311; memory native change mb 1.23; screen frames 29; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 208 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-30_before_after.png (324 x 160 px, 59 KB)

#### POR-31: Body (Manual)

- **Status:** Pass, 344 ms
- **Area:** Portrait tools
- **Started:** 2026-12-25 14:34:47
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Body; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Body at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Body changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Body painted at 60: change 3.7 inside, 0.00 outside
- **Timings:** render 293 ms
- **Measured:** change inside 3.72; change outside 0; render ms 21; memory java mb 47.60; memory java change mb -3.77; memory native mb 310; memory native change mb -1.06; screen frames 18; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 21 ms
- **Pictures:** images/POR-31_before_after.png (324 x 160 px, 56 KB)

### AI tools

#### AI-01: AI tool AI denoise

- **Status:** Skipped, 0 ms
- **Area:** AI tools
- **Started:** 2026-12-25 14:34:47
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI denoise; kind AI; model DENOISE
- **Steps:** 1. Check the model for AI denoise is on the phone (it is never downloaded by the test) 2. Apply AI denoise to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI denoise runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI denoise model is not on this phone
- **Measured:** memory java mb 47.63; memory java change mb 0.033; memory native mb 310; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-02: AI tool AI 2x detail

- **Status:** Skipped, 0 ms
- **Area:** AI tools
- **Started:** 2026-12-25 14:34:47
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI 2x detail; kind AI; model SUPER_RESOLUTION_2X
- **Steps:** 1. Check the model for AI 2x detail is on the phone (it is never downloaded by the test) 2. Apply AI 2x detail to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI 2x detail runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI 2x detail model is not on this phone
- **Measured:** memory java mb 47.66; memory java change mb 0; memory native mb 310; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-03: AI tool AI 4x detail

- **Status:** Skipped, 1 ms
- **Area:** AI tools
- **Started:** 2026-12-25 14:34:47
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI 4x detail; kind AI; model SUPER_RESOLUTION_4X
- **Steps:** 1. Check the model for AI 4x detail is on the phone (it is never downloaded by the test) 2. Apply AI 4x detail to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI 4x detail runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI 4x detail model is not on this phone
- **Measured:** memory java mb 47.73; memory java change mb 0.033; memory native mb 310; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-04: AI tool AI eraser

- **Status:** Skipped, 0 ms
- **Area:** AI tools
- **Started:** 2026-12-25 14:34:47
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI eraser; kind AI; model INPAINT
- **Steps:** 1. Check the model for AI eraser is on the phone (it is never downloaded by the test) 2. Paint a stroke over a small object on the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI eraser runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI eraser model is not on this phone
- **Measured:** memory java mb 47.76; memory java change mb 0; memory native mb 310; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-05: Heal (built in)

- **Status:** Pass, 654 ms
- **Area:** AI tools
- **Started:** 2026-12-25 14:34:47
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Heal; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Paint a stroke over a small detail 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The painted detail is removed cleanly and the rest stays the same
- **Actual:** Heal painted at 100: change 72.7 inside, 0.00 outside
- **Timings:** render 607 ms
- **Measured:** change inside 72.74; change outside 0; render ms 389; memory java mb 54.88; memory java change mb 7.09; memory native mb 310; memory native change mb -0.157; screen frames 37; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 389 ms
- **Pictures:** images/AI-05_before_after.png (484 x 160 px, 88 KB)

#### AI-06: Remove (built in)

- **Status:** Pass, 907 ms
- **Area:** AI tools
- **Started:** 2026-12-25 14:34:48
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Remove; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Paint a stroke over a small detail 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The painted detail is removed cleanly and the rest stays the same
- **Actual:** Remove painted at 100: change 75.6 inside, 0.00 outside
- **Timings:** render 837 ms
- **Measured:** change inside 75.64; change outside 0; render ms 638; memory java mb 55.02; memory java change mb 0.102; memory native mb 310; memory native change mb 0.011; screen frames 49; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 638 ms
- **Pictures:** images/AI-06_before_after.png (484 x 160 px, 87 KB)

#### AI-07: Lens blur (built in)

- **Status:** Pass, 2854 ms
- **Area:** AI tools
- **Started:** 2026-12-25 14:34:49
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Lens blur; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Apply Lens blur 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The background gets softer and the subject stays sharp
- **Actual:** Lens blur at 70: background 84% softer, overall change 32.0
- **Timings:** render 2824 ms
- **Measured:** change 31.95; background softer share 0.842; render ms 1896; memory java mb 73.11; memory java change mb 18.06; memory native mb 310; memory native change mb 0.307; screen frames 167; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Ran on the editor in 1896 ms
- **Pictures:** images/AI-07_before_after.png (324 x 160 px, 82 KB)

### Saving and export

#### EXP-01: Save as JPEG 95

- **Status:** Pass, 434 ms
- **Area:** Saving and export
- **Started:** 2026-12-25 14:34:52
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** format JPEG 95; quality 95; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as JPEG 95 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** JPEG 95: 1.0 MB in 89 ms, decoded in 47 ms, 47.9 dB
- **Timings:** encode 89 ms; decode 47 ms
- **Measured:** bytes 1013618; megabytes 0.967; encode ms 89; decode ms 47; psnr db 47.86; memory java mb 44.23; memory java change mb -28.91; memory native mb 310; memory native change mb 0.006; screen frames 26; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried on a 512 x 341 photo

#### EXP-02: Save as JPEG 80

- **Status:** Pass, 276 ms
- **Area:** Saving and export
- **Started:** 2026-12-25 14:34:52
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format JPEG 80; quality 80; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as JPEG 80 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** JPEG 80: 0.4 MB in 78 ms, decoded in 39 ms, 44.9 dB
- **Timings:** encode 78 ms; decode 39 ms
- **Measured:** bytes 410881; megabytes 0.392; encode ms 78; decode ms 39; psnr db 44.90; memory java mb 43.04; memory java change mb -1.22; memory native mb 311; memory native change mb 0.734; screen frames 14; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried on a 512 x 341 photo

#### EXP-03: Save as PNG

- **Status:** Warning, 2618 ms
- **Area:** Saving and export
- **Started:** 2026-12-25 14:34:52
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format PNG; quality 100; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as PNG 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** PNG: 4.6 MB in 2361 ms, decoded in 98 ms, 99.0 dB
- **Timings:** encode 2361 ms; decode 98 ms
- **Measured:** bytes 4810464; megabytes 4.59; encode ms 2361; decode ms 98; psnr db 99; memory java mb 58.56; memory java change mb 15.48; memory native mb 310; memory native change mb -0.698; screen frames 157; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** Saving took 2361 ms (aim under 1500 ms)
- **Remark:** Tried on a 512 x 341 photo

#### EXP-04: Save as WEBP lossless

- **Status:** Warning, 3594 ms
- **Area:** Saving and export
- **Started:** 2026-12-25 14:34:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format WEBP lossless; quality 100; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as WEBP lossless 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** WEBP lossless: 3.8 MB in 3298 ms, decoded in 144 ms, 99.0 dB
- **Timings:** encode 3298 ms; decode 144 ms
- **Measured:** bytes 3963736; megabytes 3.78; encode ms 3298; decode ms 144; psnr db 99; memory java mb 50.33; memory java change mb -8.26; memory native mb 310; memory native change mb -0.021; screen frames 215; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** Saving took 3298 ms (aim under 1500 ms)
- **Remark:** Tried on a 512 x 341 photo

#### EXP-05: Save as WEBP 90

- **Status:** Pass, 1080 ms
- **Area:** Saving and export
- **Started:** 2026-12-25 14:34:58
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format WEBP 90; quality 90; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as WEBP 90 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** WEBP 90: 0.3 MB in 822 ms, decoded in 68 ms, 44.6 dB
- **Timings:** encode 822 ms; decode 68 ms
- **Measured:** bytes 307704; megabytes 0.293; encode ms 822; decode ms 68; psnr db 44.64; memory java mb 58.19; memory java change mb 7.83; memory native mb 311; memory native change mb 0.742; screen frames 61; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried on a 512 x 341 photo

### Engine and speed

#### ENG-01: Editor runs on the graphics chip

- **Status:** Pass, 732 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:35:00
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Start the develop engine 2. Run its own check of the GPU against the CPU reference
- **Expected:** The editor runs on the GPU and matches the reference
- **Actual:** GPU (Android Emulator OpenGL ES Translator (Google SwiftShader) / OpenGL ES 3.0 (OpenGL ES 3.0 SwiftShader 4.0.0.1)); matches the reference at 91.9 dB
- **Measured:** gpu 1; reference psnr db 91.88; memory java mb 43.89; memory java change mb 6.55; memory native mb 310; memory native change mb -0.750; screen frames 15; screen dropped frames 0; screen longest frame ms 16.67
- **Pictures:** images/ENG-01_engine_reference.png (430 x 160 px, 30 KB)

#### ENG-02: Full-size develop speed

- **Status:** Warning, 5687 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:35:00
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** size 4000 x 3000
- **Steps:** 1. Develop a 12 MP picture with a typical edit at full size 2. Time it and note the memory used
- **Expected:** Under 2.5 s for 12 MP; no out-of-memory
- **Actual:** 12 MP develop: 3381 ms
- **Timings:** develop 12mp 3381 ms
- **Measured:** ms 3381; target ms 2500; limit ms 5000; memory growth mb 45.39; memory java mb 34.50; memory java change mb -9.43; memory native mb 310; memory native change mb 0.074; screen frames 337; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** 3381 ms; aim under 2500 ms
- **Remark:** Memory grew by 45 MB

#### ENG-03: Same edit, same result

- **Status:** Pass, 470 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:35:06
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Render the same edit twice 2. Compare the two results pixel by pixel
- **Expected:** Both results are identical (or within 1 level)
- **Actual:** The two renders differ by at most 0 levels
- **Measured:** max difference 0; memory java mb 51.09; memory java change mb 16.49; memory native mb 310; memory native change mb 0.028; screen frames 23; screen dropped frames 1; screen longest frame ms 33.33

#### ENG-04: Memory stays steady

- **Status:** Pass, 33998 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:35:06
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Note the memory used 2. Render 20 edits in a row 3. Note the memory again
- **Expected:** Memory grows by less than 64 MB over 20 edits (no leak)
- **Actual:** Memory grew by 13 MB over 20 edits
- **Measured:** memory growth mb 13.35; memory java mb 35.90; memory java change mb -15.22; memory native mb 310; memory native change mb 0.013; screen frames 2028; screen dropped frames 10; screen longest frame ms 83.33

#### ENG-05: Slider preview speed

- **Status:** Fail, 34246 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:35:40
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Render 30 slider changes at preview size (about 1.5 MP) 2. Time each one
- **Expected:** Under 120 ms each on average
- **Actual:** Slider preview render: 524 ms
- **Timings:** first 543 ms; slowest 628 ms
- **Measured:** ms 524; target ms 120; limit ms 400; average ms 524; slowest ms 628; renders 30; memory java mb 45.55; memory java change mb 9.58; memory native mb 317; memory native change mb 6.22; screen frames 2033; screen dropped frames 22; screen longest frame ms 117
- **Problem:** 524 ms is over the 400 ms limit

#### ORI-01: Photo saved the right way up: phone upright

- **Status:** Pass, 10 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 0
- **Steps:** 1. Feed the gravity reading of a phone held upright (0°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 0°
- **Actual:** Phone upright: every pose saves the photo at 0°
- **Measured:** poses 12; memory java mb 45.75; memory java change mb 0.164; memory native mb 317; memory native change mb 0.043; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-02: Photo saved the right way up: phone turned right

- **Status:** Pass, 2 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 90
- **Steps:** 1. Feed the gravity reading of a phone held turned right (90°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 90°
- **Actual:** Phone turned right: every pose saves the photo at 90°
- **Measured:** poses 12; memory java mb 45.78; memory java change mb 0; memory native mb 317; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-03: Photo saved the right way up: phone upside down

- **Status:** Pass, 1 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 180
- **Steps:** 1. Feed the gravity reading of a phone held upside down (180°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 180°
- **Actual:** Phone upside down: every pose saves the photo at 180°
- **Measured:** poses 12; memory java mb 45.85; memory java change mb 0.033; memory native mb 317; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-04: Photo saved the right way up: phone turned left

- **Status:** Pass, 28 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 270
- **Steps:** 1. Feed the gravity reading of a phone held turned left (270°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 270°
- **Actual:** Phone turned left: every pose saves the photo at 270°
- **Measured:** poses 12; memory java mb 45.98; memory java change mb 0.098; memory native mb 317; memory native change mb 0.054; screen frames 1; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-05: Pointing at the floor keeps the photo's rotation

- **Status:** Pass, 5 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Hold the phone each of the four ways 2. Point it at the floor or the ceiling, twisted any way 3. Read the rotation the photo would be saved with
- **Expected:** The rotation stays the way the phone was last held, as on Samsung's camera
- **Actual:** Pointed at the floor or ceiling, the photo keeps the way the phone was last held
- **Measured:** poses 288; memory java mb 46.05; memory java change mb 0.037; memory native mb 317; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 288 poses

#### MOT-01: Motion photo video can be played and its frame picked

- **Status:** Pass, 14 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Save a photo with a short video in the Motion Photo format 2. Find the video again as the gallery does 3. Compare it byte by byte and read the key-frame time
- **Expected:** The same video and key-frame time come back
- **Actual:** A motion photo's video and key-frame time are found again after saving
- **Timings:** write and read 1 ms
- **Measured:** memory java mb 46.22; memory java change mb 0.139; memory native mb 317; memory native change mb 0.304; screen frames 1; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Google Motion Photo format 1

#### SET-01: Settings search finds the right rows

- **Status:** Pass, 49 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Search for motion, HDR video, noise minimal and sound 2. Compare with the rows each should find
- **Expected:** Each search finds its rows and nothing else
- **Actual:** Settings search finds rows by title, summary, group and choices
- **Measured:** memory java mb 46.39; memory java change mb 0.135; memory native mb 317; memory native change mb 0.055; screen frames 1; screen dropped frames 0; screen longest frame ms 0

#### TRK-01: Tracking box follows a subject moving slow (a fifth of the frame a second)

- **Status:** Pass, 643 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** speed 0.6% of the width a frame
- **Steps:** 1. Start tracking a textured subject on a textured background at the tracker's size (160 px) 2. Move it along a curving path for 90 frames (3 s at 30 fps) 3. Time each update and measure how far the box is from the subject
- **Expected:** Every update under 8 ms, box centre within 35% of the subject on average, never lost
- **Actual:** Slow: box within 7% of the subject on average (worst 32%), 3.7 ms per update (slowest 5%: 4.0 ms)
- **Measured:** update ms median 3.66; update ms p95 3.99; error box mean 0.069; error box max 0.325; speed width per s 0.180; frames 90; memory java mb 62.78; memory java change mb 16.36; memory native mb 317; memory native change mb 0.017; screen frames 37; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** The screen asks for one update per preview frame (33 ms) and the box glides between updates
- **Remark:** Budget left for the frame copy: 29 ms

#### TRK-02: Tracking box follows a subject moving walking pace (more than half the frame a second)

- **Status:** Pass, 454 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:15
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** speed 2.0% of the width a frame
- **Steps:** 1. Start tracking a textured subject on a textured background at the tracker's size (160 px) 2. Move it along a curving path for 90 frames (3 s at 30 fps) 3. Time each update and measure how far the box is from the subject
- **Expected:** Every update under 8 ms, box centre within 35% of the subject on average, never lost
- **Actual:** Walking pace: box within 9% of the subject on average (worst 61%), 3.4 ms per update (slowest 5%: 3.7 ms)
- **Measured:** update ms median 3.42; update ms p95 3.66; error box mean 0.088; error box max 0.612; speed width per s 0.600; frames 90; memory java mb 54.72; memory java change mb -8.09; memory native mb 317; memory native change mb -0.040; screen frames 28; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** The screen asks for one update per preview frame (33 ms) and the box glides between updates
- **Remark:** Budget left for the frame copy: 29 ms

#### TRK-03: Tracking box follows a subject moving fast (more than the whole frame a second)

- **Status:** Pass, 443 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:16
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** speed 4.0% of the width a frame
- **Steps:** 1. Start tracking a textured subject on a textured background at the tracker's size (160 px) 2. Move it along a curving path for 90 frames (3 s at 30 fps) 3. Time each update and measure how far the box is from the subject
- **Expected:** Every update under 8 ms, box centre within 35% of the subject on average, never lost
- **Actual:** Fast: box within 9% of the subject on average (worst 62%), 3.3 ms per update (slowest 5%: 3.8 ms)
- **Measured:** update ms median 3.30; update ms p95 3.79; error box mean 0.092; error box max 0.618; speed width per s 1.20; frames 90; memory java mb 38.57; memory java change mb -16.18; memory native mb 317; memory native change mb -0.004; screen frames 25; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** The screen asks for one update per preview frame (33 ms) and the box glides between updates
- **Remark:** Budget left for the frame copy: 29 ms

#### TRK-04: Tracking box holds still on a still subject

- **Status:** Pass, 381 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:16
- **Kind:** User experience; severity if it fails: P2 minor
- **Steps:** 1. Track a subject that does not move for 90 frames 2. Measure how far the box wanders
- **Expected:** The box moves less than 6% of its size
- **Actual:** Still subject: box moved at most 0.0% of its size over 90 frames
- **Measured:** jitter box max 0; update ms median 3.25; memory java mb 51.78; memory java change mb 13.18; memory native mb 311; memory native change mb -6.23; screen frames 22; screen dropped frames 0; screen longest frame ms 16.67

#### SCN-01: Scene suggestions are right on photos with a clear scene

- **Status:** Pass, 1348 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:17
- **Kind:** Image quality; severity if it fails: P1 major
- **Steps:** 1. Run the camera's scene labeller on a dog, a cat, two dishes, four landscapes and a town hall 2. Judge each with the camera's rules 3. List every label it saw
- **Expected:** At least 8 of 10 photos get the right suggestion
- **Actual:** Right scene found on 8 of 9 sample photos
- **Measured:** pictures 9; right 8; share right 0.889; label ms median 21; memory java mb 59.96; memory java change mb 8.15; memory native mb 322; memory native change mb 10.88; screen frames 77; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** town_hall: suggested nothing, should be Building or Landscape
- **Remark:** dog (dog): Pet; label 98%; labels: Dog 99%, Pet 96%
- **Remark:** food (food): Food; label 96%; labels: Pizza 97%, Food 96%, Cuisine 90%, Fast food 83%, Bread 78%
- **Remark:** dessert (dessert): Food; label 95%; labels: Food 95%, Cuisine 88%, Vegetable 61%, Tableware 60%, Meal 60%
- **Remark:** lake (lake): Sunset; label 91%; labels: Sky 94%, Sunset 92%, Lake 88%, Rock 83%, River 78%
- **Remark:** mountain_peak (mountain peak): Landscape; label 96%; labels: Mountain 96%, Sunset 93%, Sky 93%, Rock 87%
- **Remark:** valley (valley): Landscape; label 96%; labels: Mountain 96%, Forest 85%, Sky 85%, Jungle 84%, Prairie 74%
- **Remark:** coast (coast): Snow or beach; label 80%; labels: Rock 87%, Beach 80%, Branch 78%, Bird 66%, Vacation 65%
- **Remark:** town_hall (town hall): nothing; building building 73% below 78%; landscape sky 56% below 75%; labels: Crowd 89%, Road 73%, Building 73%, Tower 73%, Leisure 67%
- **Remark:** cat (cat close up): Pet; label 99%; labels: Cat 100%, Pet 97%, Ear 80%, Textile 75%, Eyelash 73%
- **Pictures:** images/town_hall.png (320 x 426 px, 234 KB)

#### SCN-02: No false suggestions on ordinary scenes

- **Status:** Pass, 1 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:18
- **Kind:** Image quality; severity if it fails: P1 major
- **Steps:** 1. Run the labeller on floor tiles with a comb, patterned tiles, a wall, wood, jeans cloth and concrete 2. And on a car, a motorbike, a statue, a cactus, an astronaut and a coffee 3. Judge each with the camera's rules
- **Expected:** No pet, food or stage suggestion on any of them
- **Actual:** No suggestion on 12 of 12 ordinary scenes (0 false suggestions)
- **Measured:** pictures 12; right 12; share right 1; label ms median 21; memory java mb 60.06; memory java change mb 0.033; memory native mb 322; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** car_in_a_street (car in a street): nothing; no scene label; labels: Vehicle 96%, Car 89%, Wheel 84%, Bumper 76%, Tire 61%
- **Remark:** motorbike (motorbike): nothing; landscape sky 67% below 75%; labels: Vehicle 94%, Motorcycle 92%, Wheel 83%, Tire 77%, Sky 67%
- **Remark:** statue (statue): Building; label 88%; labels: Statue 98%, Monument 88%, Sky 78%, Metal 61%, Building 59%
- **Remark:** cactus (cactus): nothing; no scene label; labels: Flower 73%, Petal 72%, Plant 66%
- **Remark:** astronaut (astronaut portrait): nothing; food tableware 62% below 80%; labels: Flag 64%, Jacket 63%, Tableware 62%, Helmet 60%, Jersey 58%
- **Remark:** coffee (cup of coffee): Food; label 81%; labels: Cup 98%, Coffee 96%, Tableware 95%, Food 89%, Cuisine 82%
- **Remark:** floor_comb (grey floor tiles with a brown comb): nothing; no scene label; labels: Wall 86%, Tile 80%, Pattern 70%, Space 68%, Paper 51%
- **Remark:** blue_tiles (patterned blue wall tiles): nothing; no scene label; labels: Pattern 90%, Textile 82%, Needlework 57%
- **Remark:** plain_wall (plain painted wall): nothing; landscape sky 77% below 75%; labels: Sky 78%, Fog 69%, Monochrome 69%
- **Remark:** wood (wooden table top): nothing; no scene label; labels: Pattern 85%
- **Remark:** denim (jeans cloth): nothing; landscape sky 65% below 75%; labels: Pattern 81%, Sky 65%
- **Remark:** concrete (rough concrete): nothing; no scene label; labels: Asphalt 68%, Pattern 65%, Jeans 59%

#### SCN-03: A scene glimpsed for a moment never pops up

- **Status:** Pass, 9 ms
- **Area:** Engine and speed
- **Started:** 2026-12-25 14:36:18
- **Kind:** User experience; severity if it fails: P2 minor
- **Steps:** 1. Offer pet and food for one or two samples at a time 2. Offer a steady food scene
- **Expected:** Flashes show nothing; a steady scene shows within about 2 s
- **Actual:** Flashes never show; a steady scene shows after 3 samples (1.4 s)
- **Measured:** show after ms 1400; memory java mb 60.22; memory java change mb 0.131; memory native mb 322; memory native change mb 0.038; screen frames 1; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Sampled every 0.7 s; three of the last four samples must agree

### User experience

#### UX-CAM-OPEN: Camera opens quickly

- **Status:** Pass, 1361 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:18
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Camera; check opens quickly
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 680 ms
- **Timings:** open 680 ms
- **Measured:** elements 28; tap targets 20; open ms 680; memory java mb 49.79; memory java change mb -10.47; memory native mb 323; memory native change mb 1.19; screen frames 29; screen dropped frames 51; screen longest frame ms 267

#### UX-CAM-TAP: Camera tap targets are big enough

- **Status:** Pass, 955 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:19
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Camera; check tap targets are big enough
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 20 tap targets, 0 under 48 dp
- **Timings:** open 410 ms
- **Measured:** elements 28; tap targets 20; partly scrolled targets 6; small targets 0; smallest target dp 47.24; shutter x share 0.500; shutter y share 0.832; entry gallery 1; entry settings 0; entry switch camera 1; entry modes 1; entry looks 1; entry presets 1; memory java mb 65.37; memory java change mb 15.52; memory native mb 312; memory native change mb -11.10; screen frames 36; screen dropped frames 22; screen longest frame ms 283
- **Remark:** 6 tap targets were partly scrolled out of view and not measured

#### UX-CAM-NAME: Camera every control has a name

- **Status:** Pass, 835 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:20
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check every control has a name
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 20 of 20 tap targets have a name
- **Timings:** open 279 ms
- **Measured:** elements 28; tap targets 20; unnamed targets 0; memory java mb 53.98; memory java change mb -11.42; memory native mb 312; memory native change mb 0.109; screen frames 31; screen dropped frames 17; screen longest frame ms 100.00

#### UX-CAM-TEXT: Camera text fits

- **Status:** Pass, 648 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:21
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check text fits
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 8 texts, 0 cut off
- **Timings:** open 145 ms
- **Measured:** elements 28; tap targets 20; texts 8; cut texts 0; memory java mb 55.90; memory java change mb 1.86; memory native mb 311; memory native change mb -0.012; screen frames 21; screen dropped frames 15; screen longest frame ms 83.33

#### UX-CAM-SIZE: Camera text is readable

- **Status:** Pass, 906 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:22
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Camera; check text is readable
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 8 texts measured, 0 under 11 sp
- **Timings:** open 216 ms
- **Measured:** elements 28; tap targets 20; smallest text sp 12; tiny texts 0; memory java mb 71.78; memory java change mb 15.84; memory native mb 312; memory native change mb 0.070; screen frames 31; screen dropped frames 20; screen longest frame ms 100.00

#### UX-CAM-CONTRAST: Camera text has enough contrast

- **Status:** Pass, 909 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:23
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check text has enough contrast
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 8 texts sampled, 0 below the contrast they need
- **Timings:** open 370 ms
- **Measured:** elements 28; tap targets 20; lowest contrast 5.97; low contrast texts 0; memory java mb 65.38; memory java change mb -6.43; memory native mb 311; memory native change mb -0.770; screen frames 29; screen dropped frames 27; screen longest frame ms 167
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-CAM-BOUNDS: Camera nothing is off screen

- **Status:** Pass, 862 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:24
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check nothing is off screen
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 2 under a system bar
- **Timings:** open 265 ms
- **Measured:** elements 28; tap targets 20; off screen 0; under system bars 2; memory java mb 58.41; memory java change mb -7.01; memory native mb 311; memory native change mb -0.082; screen frames 32; screen dropped frames 17; screen longest frame ms 200
- **Remark:** "Camera settings" reaches under a system bar
- **Remark:** "Show looks" reaches under a system bar

#### UX-CAM-OVERLAP: Camera controls do not overlap

- **Status:** Warning, 770 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Camera; check controls do not overlap
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 1 pairs of overlapping tap targets
- **Timings:** open 293 ms
- **Measured:** elements 28; tap targets 20; overlapping pairs 1; memory java mb 64.66; memory java change mb 6.22; memory native mb 311; memory native change mb 0.067; screen frames 23; screen dropped frames 23; screen longest frame ms 233
- **Problem:** "Preset Daily. Show presets" overlaps "Preset strength 100%"

#### UX-SET-OPEN: Settings opens quickly

- **Status:** Pass, 1259 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:25
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Settings; check opens quickly
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 799 ms
- **Timings:** open 799 ms
- **Measured:** elements 34; tap targets 13; open ms 799; memory java mb 58.75; memory java change mb -5.94; memory native mb 311; memory native change mb 0.324; screen frames 33; screen dropped frames 43; screen longest frame ms 433

#### UX-SET-TAP: Settings tap targets are big enough

- **Status:** Warning, 644 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:27
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Settings; check tap targets are big enough
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 13 tap targets, 1 under 48 dp
- **Timings:** open 190 ms
- **Measured:** elements 34; tap targets 13; partly scrolled targets 1; small targets 1; smallest target dp 17.90; memory java mb 59.73; memory java change mb 0.946; memory native mb 311; memory native change mb -0.032; screen frames 36; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** "Search settings" is 277 x 18 dp
- **Remark:** 1 tap targets were partly scrolled out of view and not measured

#### UX-SET-NAME: Settings every control has a name

- **Status:** Pass, 499 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:27
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check every control has a name
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 13 of 13 tap targets have a name
- **Timings:** open 40 ms
- **Measured:** elements 34; tap targets 13; unnamed targets 0; memory java mb 53.49; memory java change mb -6.27; memory native mb 311; memory native change mb -0.433; screen frames 29; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SET-TEXT: Settings text fits

- **Status:** Pass, 496 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:28
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check text fits
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 21 texts, 0 cut off
- **Timings:** open 38 ms
- **Measured:** elements 34; tap targets 13; texts 21; cut texts 0; memory java mb 57.36; memory java change mb 3.83; memory native mb 311; memory native change mb -0.002; screen frames 30; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SET-SIZE: Settings text is readable

- **Status:** Pass, 490 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:28
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Settings; check text is readable
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 21 texts measured, 0 under 11 sp
- **Timings:** open 37 ms
- **Measured:** elements 34; tap targets 13; smallest text sp 13; tiny texts 0; memory java mb 66.77; memory java change mb 9.34; memory native mb 311; memory native change mb 0.004; screen frames 29; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SET-CONTRAST: Settings text has enough contrast

- **Status:** Pass, 645 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:29
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check text has enough contrast
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 21 texts sampled, 0 below the contrast they need
- **Timings:** open 189 ms
- **Measured:** elements 34; tap targets 13; lowest contrast 7.35; low contrast texts 0; memory java mb 60.54; memory java change mb -6.25; memory native mb 311; memory native change mb -0.000; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-SET-BOUNDS: Settings nothing is off screen

- **Status:** Pass, 642 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:30
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check nothing is off screen
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 185 ms
- **Measured:** elements 34; tap targets 13; off screen 0; under system bars 0; memory java mb 59.10; memory java change mb -1.48; memory native mb 311; memory native change mb 0.005; screen frames 36; screen dropped frames 3; screen longest frame ms 50.00

#### UX-SET-OVERLAP: Settings controls do not overlap

- **Status:** Pass, 483 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:30
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Settings; check controls do not overlap
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 31 ms
- **Measured:** elements 34; tap targets 13; overlapping pairs 0; memory java mb 61.55; memory java change mb 2.42; memory native mb 311; memory native change mb 0.004; screen frames 28; screen dropped frames 1; screen longest frame ms 33.33

#### UX-EDI-OPEN: Editor opens quickly

- **Status:** Pass, 1026 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:31
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Editor; check opens quickly
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 440 ms
- **Timings:** open 440 ms
- **Measured:** elements 48; tap targets 24; open ms 440; memory java mb 67.08; memory java change mb 5.50; memory native mb 320; memory native change mb 9.47; screen frames 29; screen dropped frames 32; screen longest frame ms 233

#### UX-EDI-TAP: Editor tap targets are big enough

- **Status:** Warning, 6866 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:32
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Editor; check tap targets are big enough
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 24 tap targets, 2 under 48 dp
- **Timings:** open 200 ms
- **Measured:** elements 48; tap targets 24; partly scrolled targets 1; small targets 2; smallest target dp 21.71; memory java mb 62.58; memory java change mb -4.56; memory native mb 322; memory native change mb 2.08; screen frames 262; screen dropped frames 151; screen longest frame ms 2017
- **Problem:** "Save" is 77 x 44 dp
- **Problem:** "0.00" is 54 x 22 dp
- **Remark:** 1 tap targets were partly scrolled out of view and not measured

#### UX-EDI-NAME: Editor every control has a name

- **Status:** Pass, 599 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:39
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check every control has a name
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 24 of 24 tap targets have a name
- **Timings:** open 204 ms
- **Measured:** elements 48; tap targets 24; unnamed targets 0; memory java mb 85.97; memory java change mb 23.35; memory native mb 322; memory native change mb 0.080; screen frames 32; screen dropped frames 4; screen longest frame ms 83.33

#### UX-EDI-TEXT: Editor text fits

- **Status:** Pass, 415 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:39
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check text fits
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 25 texts, 0 cut off
- **Timings:** open 36 ms
- **Measured:** elements 48; tap targets 24; texts 25; cut texts 0; memory java mb 96.63; memory java change mb 10.60; memory native mb 321; memory native change mb 0.002; screen frames 23; screen dropped frames 2; screen longest frame ms 50.00

#### UX-EDI-SIZE: Editor text is readable

- **Status:** Pass, 957 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:40
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Editor; check text is readable
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 25 texts measured, 0 under 11 sp
- **Timings:** open 591 ms
- **Measured:** elements 50; tap targets 26; smallest text sp 11; tiny texts 0; memory java mb 84.44; memory java change mb -12.22; memory native mb 322; memory native change mb 1.10; screen frames 51; screen dropped frames 7; screen longest frame ms 50.00

#### UX-EDI-CONTRAST: Editor text has enough contrast

- **Status:** Warning, 575 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:41
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check text has enough contrast
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 25 texts sampled, 22 below the contrast they need
- **Timings:** open 193 ms
- **Measured:** elements 48; tap targets 24; lowest contrast 1.42; low contrast texts 22; memory java mb 111; memory java change mb 26.58; memory native mb 322; memory native change mb -0.033; screen frames 34; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** "Save" has contrast 3.6:1
- **Problem:** "Light" has contrast 3.7:1
- **Problem:** "Colour" has contrast 3.8:1
- **Problem:** "Effects" has contrast 3.8:1
- **Problem:** "Detail" has contrast 3.8:1
- **Problem:** "Exposure" has contrast 3.8:1
- **Problem:** "0.00" has contrast 2.2:1
- **Problem:** "Contrast" has contrast 3.8:1
- **Problem:** and 14 more
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-EDI-BOUNDS: Editor nothing is off screen

- **Status:** Pass, 976 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:41
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check nothing is off screen
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 567 ms
- **Measured:** elements 50; tap targets 26; off screen 0; under system bars 0; memory java mb 84.44; memory java change mb -27.84; memory native mb 322; memory native change mb 0.031; screen frames 54; screen dropped frames 5; screen longest frame ms 50.00

#### UX-EDI-OVERLAP: Editor controls do not overlap

- **Status:** Pass, 587 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:42
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Editor; check controls do not overlap
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 204 ms
- **Measured:** elements 48; tap targets 24; overlapping pairs 0; memory java mb 115; memory java change mb 30.60; memory native mb 322; memory native change mb -0.023; screen frames 34; screen dropped frames 1; screen longest frame ms 33.33

#### UX-GAL-OPEN: Gallery opens quickly

- **Status:** Pass, 1152 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:43
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Gallery; check opens quickly
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 739 ms
- **Timings:** open 739 ms
- **Measured:** elements 22; tap targets 15; open ms 739; memory java mb 90.39; memory java change mb -14.85; memory native mb 332; memory native change mb 9.69; screen frames 28; screen dropped frames 37; screen longest frame ms 200

#### UX-GAL-TAP: Gallery tap targets are big enough

- **Status:** Pass, 423 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:44
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Gallery; check tap targets are big enough
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 15 tap targets, 0 under 48 dp
- **Timings:** open 20 ms
- **Measured:** elements 22; tap targets 15; partly scrolled targets 0; small targets 0; smallest target dp 48; edit button 0; memory java mb 66.57; memory java change mb 8.66; memory native mb 331; memory native change mb -1.11; screen frames 23; screen dropped frames 3; screen longest frame ms 50.00

#### UX-GAL-NAME: Gallery every control has a name

- **Status:** Pass, 438 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:44
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check every control has a name
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 15 of 15 tap targets have a name
- **Timings:** open 14 ms
- **Measured:** elements 22; tap targets 15; unnamed targets 0; memory java mb 78.64; memory java change mb 12.03; memory native mb 331; memory native change mb 0.002; screen frames 26; screen dropped frames 0; screen longest frame ms 16.67

#### UX-GAL-TEXT: Gallery text fits

- **Status:** Pass, 421 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:45
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check text fits
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 7 texts, 0 cut off
- **Timings:** open 16 ms
- **Measured:** elements 22; tap targets 15; texts 7; cut texts 0; memory java mb 66.41; memory java change mb 7.84; memory native mb 331; memory native change mb -0.003; screen frames 24; screen dropped frames 1; screen longest frame ms 33.33

#### UX-GAL-SIZE: Gallery text is readable

- **Status:** Pass, 578 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:45
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Gallery; check text is readable
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 7 texts measured, 0 under 11 sp
- **Timings:** open 163 ms
- **Measured:** elements 22; tap targets 15; smallest text sp 12; tiny texts 0; memory java mb 60.63; memory java change mb -5.81; memory native mb 331; memory native change mb 0.007; screen frames 35; screen dropped frames 0; screen longest frame ms 16.67

#### UX-GAL-CONTRAST: Gallery text has enough contrast

- **Status:** Pass, 564 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:46
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check text has enough contrast
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 7 texts sampled, 0 below the contrast they need
- **Timings:** open 163 ms
- **Measured:** elements 22; tap targets 15; lowest contrast 8.59; low contrast texts 0; memory java mb 71.56; memory java change mb 10.89; memory native mb 331; memory native change mb -0.002; screen frames 34; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-GAL-BOUNDS: Gallery nothing is off screen

- **Status:** Pass, 569 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:46
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check nothing is off screen
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 164 ms
- **Measured:** elements 22; tap targets 15; off screen 0; under system bars 0; memory java mb 69.72; memory java change mb -1.87; memory native mb 331; memory native change mb 0.002; screen frames 31; screen dropped frames 4; screen longest frame ms 66.67

#### UX-GAL-OVERLAP: Gallery controls do not overlap

- **Status:** Warning, 427 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:47
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Gallery; check controls do not overlap
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 2 pairs of overlapping tap targets
- **Timings:** open 19 ms
- **Measured:** elements 22; tap targets 15; overlapping pairs 2; memory java mb 71.78; memory java change mb 2.02; memory native mb 331; memory native change mb 0.003; screen frames 22; screen dropped frames 3; screen longest frame ms 33.33
- **Problem:** "Lumora" overlaps "Self-test 439 of 472 · UX-GAL-OVERLAP"
- **Problem:** "All photos" overlaps "Self-test 439 of 472 · UX-GAL-OVERLAP"

#### UX-SEL-OPEN: Self-test opens quickly

- **Status:** Pass, 820 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:47
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Self-test; check opens quickly
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 196 ms
- **Timings:** open 196 ms
- **Measured:** elements 63; tap targets 21; open ms 196; memory java mb 64.47; memory java change mb -7.34; memory native mb 331; memory native change mb 0.047; screen frames 46; screen dropped frames 3; screen longest frame ms 66.67

#### UX-SEL-TAP: Self-test tap targets are big enough

- **Status:** Warning, 691 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:48
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Self-test; check tap targets are big enough
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 21 tap targets, 1 under 48 dp
- **Timings:** open 65 ms
- **Measured:** elements 63; tap targets 21; partly scrolled targets 2; small targets 1; smallest target dp 44.19; memory java mb 71.24; memory java change mb 6.74; memory native mb 331; memory native change mb 0.030; screen frames 39; screen dropped frames 2; screen longest frame ms 33.34
- **Problem:** "All" is 44 x 48 dp
- **Remark:** 2 tap targets were partly scrolled out of view and not measured

#### UX-SEL-NAME: Self-test every control has a name

- **Status:** Pass, 812 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:49
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check every control has a name
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 21 of 21 tap targets have a name
- **Timings:** open 205 ms
- **Measured:** elements 62; tap targets 21; unnamed targets 0; memory java mb 79.83; memory java change mb 8.56; memory native mb 331; memory native change mb -0.014; screen frames 49; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SEL-TEXT: Self-test text fits

- **Status:** Pass, 772 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:50
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check text fits
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 42 texts, 0 cut off
- **Timings:** open 202 ms
- **Measured:** elements 63; tap targets 21; texts 42; cut texts 0; memory java mb 80.14; memory java change mb 0.270; memory native mb 331; memory native change mb 0.028; screen frames 46; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SEL-SIZE: Self-test text is readable

- **Status:** Pass, 685 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:50
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Self-test; check text is readable
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 42 texts measured, 0 under 11 sp
- **Timings:** open 85 ms
- **Measured:** elements 63; tap targets 21; smallest text sp 13; tiny texts 0; memory java mb 78.78; memory java change mb -1.39; memory native mb 331; memory native change mb 0.003; screen frames 39; screen dropped frames 1; screen longest frame ms 33.33

#### UX-SEL-CONTRAST: Self-test text has enough contrast

- **Status:** Pass, 671 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:51
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check text has enough contrast
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 41 texts sampled, 0 below the contrast they need
- **Timings:** open 103 ms
- **Measured:** elements 62; tap targets 21; lowest contrast 5.99; low contrast texts 0; memory java mb 57.84; memory java change mb -3.47; memory native mb 331; memory native change mb -0.001; screen frames 38; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-SEL-BOUNDS: Self-test nothing is off screen

- **Status:** Pass, 780 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:52
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check nothing is off screen
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 1 under a system bar
- **Timings:** open 203 ms
- **Measured:** elements 63; tap targets 21; off screen 0; under system bars 1; memory java mb 76.07; memory java change mb 18.19; memory native mb 331; memory native change mb -0.021; screen frames 46; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** "CAM-ZOOM-02 Photo at 1x, Warning" reaches under a system bar

#### UX-SEL-OVERLAP: Self-test controls do not overlap

- **Status:** Pass, 776 ms
- **Area:** User experience
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Self-test; check controls do not overlap
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 202 ms
- **Measured:** elements 62; tap targets 21; overlapping pairs 0; memory java mb 66.50; memory java change mb -9.60; memory native mb 331; memory native change mb 0.010; screen frames 46; screen dropped frames 1; screen longest frame ms 33.33

### Usability

#### USE-01: Shutter is in easy thumb reach

- **Status:** Pass, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: the shutter's centre is in the lower third of the screen and within the middle 60% of its width
- **Expected:** The shutter's centre is in the lower third of the screen and within the middle 60% of its width
- **Actual:** Shutter centre at 50% across and 83% down
- **Measured:** shutter x share 0.500; shutter y share 0.832; memory java mb 66.53; memory java change mb 0; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-02: Main actions are one tap from the camera

- **Status:** Warning, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: gallery, mode switch, lens switch, flash, settings and preset strip are all visible on the camera screen without opening anything
- **Expected:** Gallery, mode switch, lens switch, flash, settings and preset strip are all visible on the camera screen without opening anything
- **Actual:** 5 of 6 main actions are on the camera screen
- **Measured:** entry gallery 1; entry settings 0; entry switch camera 1; entry modes 1; entry looks 1; entry presets 1; memory java mb 66.60; memory java change mb 0.033; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** Not found on the camera screen: settings

#### USE-03: Shutter to saved photo is quick

- **Status:** Fail, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P1 major
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: in Photo mode at 1x a photo is saved in under 1.5 s on average; over 3 s fails
- **Expected:** In Photo mode at 1x a photo is saved in under 1.5 s on average; over 3 s fails
- **Actual:** Shutter to saved, Photo 1x: 11764 ms
- **Measured:** ms 11764; target ms 1500; limit ms 3000; memory java mb 66.63; memory java change mb 0; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** 11764 ms is over the 3000 ms limit

#### USE-04: Switching camera mode is quick

- **Status:** Pass, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: each mode switch is ready to shoot in under 1.2 s on average; over 2.5 s fails
- **Expected:** Each mode switch is ready to shoot in under 1.2 s on average; over 2.5 s fails
- **Actual:** Average mode switch: 464 ms (target 1200 ms)
- **Measured:** ms 464; target ms 1200; limit ms 2500; memory java mb 66.70; memory java change mb 0.037; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-05: Zoom steps respond at once

- **Status:** Pass, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: each zoom step is applied in under 400 ms; over 1 s fails
- **Expected:** Each zoom step is applied in under 400 ms; over 1 s fails
- **Actual:** Slowest zoom step: 0 ms (target 400 ms)
- **Measured:** ms 0; target ms 400; limit ms 1000; memory java mb 66.77; memory java change mb 0.033; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-06: Editor opens quickly

- **Status:** Pass, 0 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: a 12 MP photo opens in the editor, ready to edit, in under 1.5 s
- **Expected:** A 12 MP photo opens in the editor, ready to edit, in under 1.5 s
- **Actual:** Editor open: 440 ms (target 1500 ms)
- **Measured:** ms 440; target ms 1500; limit ms 3000; memory java mb 66.80; memory java change mb 0; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-07: Editor sliders feel live

- **Status:** Fail, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: a slider change renders the preview-size picture in under 120 ms on average
- **Expected:** A slider change renders the preview-size picture in under 120 ms on average
- **Actual:** Average slider render: 524 ms
- **Measured:** ms 524; target ms 120; limit ms 400; memory java mb 66.86; memory java change mb 0.033; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** 524 ms is over the 400 ms limit

#### USE-08: Every capture gives feedback

- **Status:** Pass, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P1 major
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: every photo case reported a saved photo or a clear error; none was silent
- **Expected:** Every photo case reported a saved photo or a clear error; none was silent
- **Actual:** 11 of 11 captures ended with a saved file or a clear error
- **Measured:** silent 0; memory java mb 66.90; memory java change mb 0; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-09: Few steps from shot to edit

- **Status:** Warning, 0 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P3 cosmetic
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: from the camera, the last photo opens in the editor in 2 taps or fewer (thumbnail, then Edit)
- **Expected:** From the camera, the last photo opens in the editor in 2 taps or fewer (thumbnail, then Edit)
- **Actual:** 3 taps from the camera to the editor
- **Measured:** taps 3; memory java mb 66.97; memory java change mb 0.037; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** Takes 3 taps; 2 is the aim

#### USE-10: Buttons follow one style

- **Status:** Warning, 1 ms
- **Area:** Usability
- **Started:** 2026-12-25 14:36:53
- **Kind:** Usability; severity if it fails: P3 cosmetic
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: every screen's tap targets are at least 48 dp, have a name, and none overlap (Style A, clean line)
- **Expected:** Every screen's tap targets are at least 48 dp, have a name, and none overlap (Style A, clean line)
- **Actual:** 10 of 15 screen checks on tap targets, names and overlaps passed
- **Measured:** checks with problems 5; memory java mb 67.03; memory java change mb 0.033; memory native mb 331; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** UX-CAM-OVERLAP: 1 pairs of overlapping tap targets
- **Problem:** UX-SET-TAP: 13 tap targets, 1 under 48 dp
- **Problem:** UX-EDI-TAP: 24 tap targets, 2 under 48 dp
- **Problem:** UX-GAL-OVERLAP: 2 pairs of overlapping tap targets
- **Problem:** UX-SEL-TAP: 21 tap targets, 1 under 48 dp

### Restarts, interrupts and storage

#### ROB-SET-01: App settings survive a restart

- **Status:** Pass, 35 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:53
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store settings
- **Steps:** 1. Open a throwaway copy of the App settings store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** App settings: all 38 settings came back after a restart
- **Measured:** fields 38; lost 0; memory java mb 67.36; memory java change mb 0.299; memory native mb 331; memory native change mb 0.016; screen frames 2; screen dropped frames 0; screen longest frame ms 16.67

#### ROB-SET-02: Last preset, its edits and the mode survive a restart

- **Status:** Pass, 82 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:53
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store session
- **Steps:** 1. Open a throwaway copy of the Last preset, its edits and the mode store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Last preset, its edits and the mode: all 57 settings came back after a restart
- **Measured:** fields 57; lost 0; memory java mb 67.63; memory java change mb 0.233; memory native mb 331; memory native change mb 0.014; screen frames 1; screen dropped frames 0; screen longest frame ms 0

#### ROB-SET-03: Pro video and camera extras survive a restart

- **Status:** Pass, 103 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:53
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store pro_video
- **Steps:** 1. Open a throwaway copy of the Pro video and camera extras store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Pro video and camera extras: all 39 settings came back after a restart
- **Measured:** fields 39; lost 0; memory java mb 67.96; memory java change mb 0.299; memory native mb 331; memory native change mb 0.010; screen frames 4; screen dropped frames 4; screen longest frame ms 50.00

#### ROB-SET-04: Smart camera survive a restart

- **Status:** Pass, 20 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store smart_camera
- **Steps:** 1. Open a throwaway copy of the Smart camera store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Smart camera: all 3 settings came back after a restart
- **Measured:** fields 3; lost 0; memory java mb 68.20; memory java change mb 0.205; memory native mb 331; memory native change mb 0.052; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### ROB-SET-05: Battery care survive a restart

- **Status:** Pass, 59 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store care
- **Steps:** 1. Open a throwaway copy of the Battery care store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Battery care: all 7 settings came back after a restart
- **Measured:** fields 7; lost 0; memory java mb 68.40; memory java change mb 0.201; memory native mb 331; memory native change mb -0.025; screen frames 2; screen dropped frames 0; screen longest frame ms 16.67

#### ROB-SET-06: Your own presets survive a restart

- **Status:** Pass, 81 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store presets
- **Steps:** 1. Open a throwaway copy of the Your own presets store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Your own presets: all 55 settings came back after a restart
- **Measured:** fields 55; lost 0; memory java mb 68.70; memory java change mb 0.266; memory native mb 331; memory native change mb 0.052; screen frames 3; screen dropped frames 2; screen longest frame ms 33.33

#### ROB-SET-07: A damaged settings file doesn't stop the app

- **Status:** Pass, 113 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:54
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Write unreadable bytes into a throwaway copy of each settings file 2. Open it the way the app opens its own
- **Expected:** Each store opens with its defaults instead of failing
- **Actual:** All 6 settings files start fresh when damaged
- **Measured:** stores 6; memory java mb 69.13; memory java change mb 0.401; memory native mb 331; memory native change mb 0.013; screen frames 5; screen dropped frames 2; screen longest frame ms 33.33

#### ROB-INT-01: Camera taken away while the viewfinder runs

- **Status:** Pass, 9129 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:36:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** During while the viewfinder runs
- **Steps:** 1. Open the camera in Photo mode 2. Take the camera away, as a phone call or another app would 3. Give it back and time how long until it is ready 4. Take a photo
- **Expected:** The camera is back within 1.5 s, and the next photo saves
- **Actual:** Camera taken away while the viewfinder runs: back in 102 ms, next photo saved
- **Timings:** back 102 ms; after bind 0 ms; after zoom apply 0 ms; after shutter to frames 1936 ms; after shutter to saved 5518 ms
- **Measured:** back ms 102; after shutter to saved ms 5518; memory java mb 74.82; memory java change mb 5.65; memory native mb 332; memory native change mb 1.02; screen frames 381; screen dropped frames 168; screen longest frame ms 183
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/29 in 1933 ms (lag 1808 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 2790 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 1936 ms, finished in 3440 ms (look 3410 ms)
- **Full-size files:** ROB-INT-01_photo_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### ROB-INT-02: Camera taken away while a photo is saving

- **Status:** Pass, 11245 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:37:03
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** During while a photo is saving
- **Steps:** 1. Open the camera in Photo mode and press the shutter 2. Take the camera away, as a phone call or another app would 3. Give it back and time how long until it is ready 4. Take a photo
- **Expected:** The camera is back within 1.5 s, the photo is kept or the app says it was lost, and the next photo saves
- **Actual:** Camera taken away while a photo is saving: back in 114 ms, next photo saved
- **Timings:** shutter 1693 ms; photo ended 2642 ms; back 114 ms; after bind 1 ms; after zoom apply 0 ms; after shutter to frames 1839 ms; after shutter to saved 5234 ms
- **Measured:** back ms 114; after shutter to saved ms 5234; memory java mb 80.16; memory java change mb 5.30; memory native mb 332; memory native change mb -0.040; screen frames 475; screen dropped frames 194; screen longest frame ms 217
- **Remark:** The photo being saved was kept
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/30 in 1683 ms (lag 1630 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 793 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 1690 ms, finished in 939 ms (look 936 ms)
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/31 in 1835 ms (lag 1674 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 2618 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 1839 ms, finished in 3267 ms (look 3265 ms)
- **Full-size files:** ROB-INT-02_photo_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### ROB-INT-03: Camera taken away while a video records

- **Status:** Fail, 10101 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:37:14
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** During while a video records
- **Steps:** 1. Open the camera in Photo mode and start a video 2. Take the camera away, as a phone call or another app would 3. Give it back and time how long until it is ready 4. Take a photo
- **Expected:** The camera is back within 1.5 s, the clip so far is kept or the app says it was lost, and the next photo saves
- **Actual:** Camera taken away while a video records: back in 260 ms, next photo saved
- **Timings:** clip ended 293 ms; back 260 ms; after bind 0 ms; after zoom apply 0 ms; after shutter to frames 1882 ms; after shutter to saved 4500 ms
- **Measured:** back ms 260; after shutter to saved ms 4500; memory java mb 75.87; memory java change mb -4.35; memory native mb 332; memory native change mb 0.254; screen frames 311; screen dropped frames 280; screen longest frame ms 267
- **Problem:** What was in progress was lost and the app said nothing
- **Remark:** App log, error: [CameraEngine] Recording finalized with error 8 (no valid data) after 0.0 s, stopped by camera closed
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/32 in 1826 ms (lag 1689 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 2028 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 1882 ms, finished in 2566 ms (look 2545 ms)
- **Full-size files:** ROB-INT-03_photo_1.0x.jpg (960 x 1280 px, 224 KB, JPG)

#### ROB-STO-01: Free space on this phone

- **Status:** Pass, 18 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:37:24
- **Kind:** Functional; severity if it fails: P3 cosmetic
- **Steps:** 1. Read the free space and how many photos fit
- **Expected:** Over 500 MB free, so photos and videos can save
- **Actual:** 4.4 GB free, about 893 photos
- **Measured:** free gb 4.36; photos left 893; memory java mb 76.00; memory java change mb 0.033; memory native mb 332; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### ROB-STO-02: Low-space note on the viewfinder

- **Status:** Pass, 1 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:37:24
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Ask the viewfinder's note for 400 MB, 40 MB and no space, in photo and video
- **Expected:** A note shows at low and no space in photo and video, and none with plenty of space
- **Actual:** The free-space note shows at low space: 0.4 GB free · about 80 photos
- **Measured:** memory java mb 76.04; memory java change mb 0.037; memory native mb 332; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### ROB-STO-03: Storage fills during a recording

- **Status:** Pass, 2 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:37:25
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Ask what the app says when a recording stops because storage is full, kept and lost
- **Expected:** The message says the storage is full and whether the clip was kept
- **Actual:** Storage full while recording says: "Recording stopped and saved: the storage is full."
- **Measured:** memory java mb 76.10; memory java change mb 0.033; memory native mb 332; memory native change mb -0.001; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** If the clip is lost: "Recording not saved: the storage is full."

#### ROB-STO-04: Temporary files stay small

- **Status:** Pass, 5 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-25 14:37:25
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Measure the app's temporary files
- **Expected:** Under 500 MB of temporary files after the run's edits and exports
- **Actual:** 9 MB of temporary files
- **Measured:** temp mb 8.99; memory java mb 76.17; memory java change mb 0.033; memory native mb 332; memory native change mb 0.001; screen frames 0; screen dropped frames 0; screen longest frame ms 0

### Each preset on the camera

#### PRE-SHOT-01: Daily: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-02: Daylight RAW: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-03: Portrait 3x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-04: Night: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-05: Tripod night RAW: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-06: Action: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-07: Zoom 5x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-08: Video 4K30: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-09: Golden hour: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-10: Landscape: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-11: Architecture 0.6x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-12: Portrait 3x warm: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-13: Food: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-14: Close-up / macro: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-15: Concert: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-16: Kids & pets: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-17: Night city: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge SMART; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-18: Selfie natural: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-19: Selfie bright: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-20: Selfie warm glow: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-21: Selfie portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-22: Selfie beauty: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-23: Selfie night: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-24: Reels 1080p: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-25: Vlog selfie: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Record 2 seconds and stop 5. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-26: Cinematic 24: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-27: Cinematic flat: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-28: Cinematic night: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-29: Smooth 60: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-30: Slow-mo 240: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-31: Slow-mo 120: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-32: Beauty portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-33: Vivid everyday: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-34: True tone: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-35: Mono street: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-36: Film 400: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-37: Vivid: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-38: Muted fade: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-39: Selfie B&W: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-40: Cinematic B&W: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-41: Cinematic film: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-42: HDR 60: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-43: Vlog walk: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-44: Moon: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-45: Sport 5x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-46: Street zone focus: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-47: Backlit portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-48: Snow & beach: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-49: Smart photo: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-50: Night stack: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-51: HDR merge: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-52: Original: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-25 14:25:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Original; id builtin.original; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

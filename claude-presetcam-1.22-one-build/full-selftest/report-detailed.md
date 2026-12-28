# Lumora full self-test

- **Run:** 20261228_160243, started 2026-12-28 16:02:43
- **State:** Finished, 472 of 472 cases done, 0 left, 12m 19s of testing
- **Kind of run:** Part run: 404 cases tested, 52 left out when the run was started
- **App:** 1.23.26 (68, debug build)
- **Phone:** Google sdk_gphone64_x86_64, Android Android 17 (API 37), screen 1080 x 2400 px, 420 dpi
- **Phone at start:** battery 100% charging, battery 25.0 C, heat none, phone memory free 5890 MB of 8324 MB, app heap 16 MB, at 16:02:43
- **Build:** Debug build: Android runs it without full compilation, so merges, edits and saving take several times longer than in the APK without "debug" in its name. Read every speed result here as too slow.
- **Phone now:** battery 100% charging, battery 25.0 C, heat none, phone memory free 6219 MB of 8324 MB, app heap 84 MB, at 16:15:05
- **Time:** 12m 19s of testing, 2026-12-28 16:02:43 to 2026-12-28 16:15:03 (12m 20s on the clock)
- **Results:** 370 pass, 15 warning, 19 fail, 0 error, 68 skipped

## Score card (cases tested in this run only)

**Photo** 4.0/10 · **Video** 3.3/10 · **Editor** 9.6/10 · **Presets and looks** 10.0/10 · **Speed** 8.6/10 · **UX and usability** 8.2/10

## Slowest 10 cases

| Case | Title | Status | Time |
|---|---|---|---|
| CAM-MODE-01 | Auto mode takes a photo | Fail | 94075 ms |
| CAM-MODE-06 | Beauty mode takes a photo | Fail | 80620 ms |
| CAM-MODE-03 | Pro mode takes a photo | Fail | 34878 ms |
| ENG-05 | Slider preview speed | Fail | 34215 ms |
| ENG-04 | Memory stays steady | Pass | 33323 ms |
| CAM-MODE-02 | Photo mode takes a photo | Fail | 28887 ms |
| ROB-INT-03 | Camera taken away while a video records | Fail | 13266 ms |
| ROB-INT-02 | Camera taken away while a photo is saving | Pass | 12704 ms |
| ROB-INT-01 | Camera taken away while the viewfinder runs | Pass | 11155 ms |
| CAM-FRONT-01 | Front camera takes a selfie | Fail | 9089 ms |

## Camera speed by mode

| Case | Mode | Zoom | Tap to capture | Tap to saved | Save |
|---|---|---|---|---|---|
| CAM-MODE-01 | Auto | 1x | 20327 ms | 88055 ms | 3553 ms |
| CAM-MODE-02 | Photo | 1x | 8315 ms | 25259 ms | 824 ms |
| CAM-MODE-03 | Pro | 1x | 8377 ms | 32275 ms | 1350 ms |
| CAM-MODE-06 | Beauty | 1x | 25757 ms | 76906 ms | 2312 ms |
| CAM-MODE-07 | RAW HDR | 1x |  | 2973 ms | 2312 ms |
| CAM-ZOOM-02 | Photo | 1x | 2280 ms | 3593 ms |  |
| CAM-FRONT-01 | Photo |  |  | 6659 ms |  |
| CAM-VID-01 | Video |  | 99 ms | 46 ms |  |
| CAM-VID-02 | Pro video |  | 29 ms | 1341 ms |  |

## Summary by area

| Area | Cases | Done | Pass | Warn | Fail | Error | Skip | Time |
|---|---|---|---|---|---|---|---|---|
| Camera modes and zoom | 32 | 32 | 11 | 0 | 9 | 0 | 12 | 4m 48s |
| Presets | 105 | 105 | 105 | 0 | 0 | 0 | 0 | 59s |
| Looks | 19 | 19 | 18 | 1 | 0 | 0 | 0 | 36s |
| Editor sliders | 97 | 97 | 96 | 1 | 0 | 0 | 0 | 1m 57s |
| Editor tools | 41 | 41 | 41 | 0 | 0 | 0 | 0 | 18s |
| Portrait tools | 31 | 31 | 24 | 3 | 4 | 0 | 0 | 47s |
| AI tools | 7 | 7 | 3 | 0 | 0 | 0 | 4 | 4s |
| Saving and export | 5 | 5 | 3 | 2 | 0 | 0 | 0 | 8s |
| Engine and speed | 19 | 19 | 17 | 1 | 1 | 0 | 0 | 1m 17s |
| User experience | 40 | 40 | 34 | 5 | 1 | 0 | 0 | 39s |
| Usability | 10 | 10 | 5 | 2 | 3 | 0 | 0 | 0s |
| Restarts, interrupts and storage | 14 | 14 | 13 | 0 | 1 | 0 | 0 | 37s |
| Each preset on the camera | 52 | 52 | 0 | 0 | 0 | 0 | 52 | 0s |

## Problems (34)

- **CAM-MODE-01** Fail, P1 major: Auto mode takes a photo. Took 88055 ms to save, over twice the 2500 ms limit
- **CAM-MODE-02** Fail, P1 major: Photo mode takes a photo. Took 25259 ms to save, over twice the 1000 ms limit
- **CAM-MODE-03** Fail, P1 major: Pro mode takes a photo. Took 32275 ms to save, over twice the 1000 ms limit
- **CAM-MODE-06** Fail, P1 major: Beauty mode takes a photo. Took 76906 ms to save, over twice the 3000 ms limit
- **CAM-MODE-07** Fail, P1 major: RAW HDR mode takes a photo. No photo: The RAW burst could not be captured
- **CAM-ZOOM-02** Fail, P1 major: Photo at 1x. Took 3593 ms to save, over twice the 1000 ms limit
- **CAM-FRONT-01** Fail, P1 major: Front camera takes a selfie. No photo: The camera is restarting. Take the photo again in a moment
- **CAM-VID-01** Fail, P1 major: Video records a clip. The app logged 1 error during this case and carried on: [CameraEngine] Recording finalized with error 8 (no valid data) after 0.0 s, stopped by shutter button | java.lang.RuntimeException: Recording was stopped before any data could be produced.
- **UX-EDI-OPEN** Fail, P1 major: Editor opens quickly. Took 7025 ms to open (over 2000 ms)
- **USE-03** Fail, P1 major: Shutter to saved photo is quick. 14426 ms is over the 3000 ms limit
- **ROB-INT-03** Fail, P1 major: Camera taken away while a video records. What was in progress was lost and the app said nothing
- **PRO-LIVE-08** Fail, P2 minor: Pro: Manual focus to 50 cm shows at once. Not shown after 5 s (turned 8 ms after the first stop)
- **POR-03** Fail, P2 minor: Acne (Auto). 3 of 6 spots were left in place (spot 2: 0%, spot 5: 0%, spot 6: 0% removed)
- **POR-15** Fail, P2 minor: Eye size (Auto). Only 0.347% of the photo changed by more than 3 levels: under what anyone sees
- **POR-23** Fail, P2 minor: Teeth fix (Auto). Only 0.143% of the photo changed by more than 3 levels: under what anyone sees
- **POR-27** Fail, P2 minor: Nose (Auto). Only 0.449% of the photo changed by more than 3 levels: under what anyone sees
- **ENG-05** Fail, P2 minor: Slider preview speed. 496 ms is over the 400 ms limit
- **USE-06** Fail, P2 minor: Editor opens quickly. 7025 ms is over the 3000 ms limit
- **USE-07** Fail, P2 minor: Editor sliders feel live. 496 ms is over the 400 ms limit
- **LOOK-15** Warning, P2 minor: Look Mono red filter. coffee: Brightness jumps by 51 levels
- **DEV-MIX-07** Warning, P2 minor: Combined edit: Strong (stress). chart: Brightness jumps by 45 levels
- **POR-01** Warning, P2 minor: Smooth (Auto). The face's light and shade changed by 1.8 levels: it looks flatter
- **POR-07** Warning, P2 minor: Redness (Auto). The whole face's colour shifted by 5.3 levels
- **POR-11** Warning, P2 minor: Whiten (Auto). The lips changed by 3.1 levels
- **EXP-03** Warning, P2 minor: Save as PNG. Saving took 2720 ms (aim under 1500 ms)
- **EXP-04** Warning, P2 minor: Save as WEBP lossless. Saving took 3359 ms (aim under 1500 ms)
- **ENG-02** Warning, P2 minor: Full-size develop speed. 3075 ms; aim under 2500 ms
- **UX-SET-OPEN** Warning, P2 minor: Settings opens quickly. Took 1128 ms to open (aim under 800 ms)
- **UX-SET-TAP** Warning, P2 minor: Settings tap targets are big enough. "Search settings" is 277 x 18 dp
- **UX-EDI-CONTRAST** Warning, P2 minor: Editor text has enough contrast. "Save" has contrast 3.6:1
- **UX-GAL-OVERLAP** Warning, P2 minor: Gallery controls do not overlap. "Lumora" overlaps "Self-test 439 of 472 · UX-GAL-OVERLAP"
- **UX-SEL-TAP** Warning, P2 minor: Self-test tap targets are big enough. "All" is 44 x 48 dp
- **USE-09** Warning, P3 cosmetic: Few steps from shot to edit. Takes 3 taps; 2 is the aim
- **USE-10** Warning, P3 cosmetic: Buttons follow one style. UX-SET-TAP: 13 tap targets, 1 under 48 dp

## All cases

### Camera modes and zoom

#### CAM-MODE-01: Auto mode takes a photo

- **Status:** Fail, 94075 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Auto; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Auto 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Auto photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Auto at 1x: 1.2 MP photo, saved in 88055 ms, brightness 90, 0.0% clipped
- **Timings:** bind 586 ms; zoom apply 0 ms; shutter to frames 20327 ms; shutter to saved 88055 ms; merge 46781 ms; save 3553 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 90.35; contrast std 58.97; saturation 0.423; clip high pct 0; clip low pct 0; sharpness 4.72; shutter to saved ms 88055; silent 0; memory java mb 76.80; memory java change mb 59.82; memory native mb 65.37; memory native change mb 42.81; screen frames 3622; screen dropped frames 1939; screen longest frame ms 7967
- **Problem:** Took 88055 ms to save, over twice the 2500 ms limit
- **Remark:** Saved as JPEG
- **Remark:** SMART 4 frames
- **Remark:** Noise 59.0
- **Remark:** Stage, [Stack] SMART steps: load 30512 ms, add 7147 ms, waited 23977 ms, finish 9716 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 46781 ms, encode and save 3553 ms, peak heap 89 MB of 576 MB, native 66 MB
- **Remark:** Stage, [CaptureFinisher] Finished 960x1280: noise=0.0 detail=0.00 skin=none chroma=0.3 faces=0 threads=1 in 4954 ms
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 20327 ms, finished in 67323 ms (merge 46781 ms, save 3553 ms, look 16638 ms)
- **Pictures:** images/CAM-MODE-01_auto_1.0x.jpg (768 x 1024 px, 99 KB), images/CAM-MODE-01_auto_1.0x_100pct_centre.jpg (960 x 1024 px, 204 KB), images/CAM-MODE-01_auto_1.0x_100pct_corner.jpg (960 x 1024 px, 203 KB)
- **Full-size files:** CAM-MODE-01_auto_1.0x.jpg (960 x 1280 px, 245 KB, JPG)

#### CAM-MODE-02: Photo mode takes a photo

- **Status:** Fail, 28887 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:04:17
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Photo; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Photo 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Photo photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Photo at 1x: 1.2 MP photo, saved in 25259 ms, brightness 101, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 0 ms; shutter to frames 8315 ms; shutter to saved 25259 ms; merge 15523 ms; save 824 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.61; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.00; shutter to saved ms 25259; silent 0; memory java mb 24.89; memory java change mb -51.94; memory native mb 64.97; memory native change mb -0.401; screen frames 1062; screen dropped frames 616; screen longest frame ms 1283
- **Problem:** Took 25259 ms to save, over twice the 1000 ms limit
- **Remark:** Saved as JPEG
- **Remark:** SMART 4 frames
- **Remark:** Noise 47.6
- **Remark:** Stage, [Stack] SMART steps: load 11606 ms, add 2321 ms, waited 9529 ms, finish 2472 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 15523 ms, encode and save 824 ms, peak heap 82 MB of 576 MB, native 95 MB
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 8314 ms, finished in 16679 ms (merge 15523 ms, save 824 ms)
- **Pictures:** images/CAM-MODE-02_photo_1.0x.jpg (768 x 1024 px, 87 KB), images/CAM-MODE-02_photo_1.0x_100pct_centre.jpg (960 x 1024 px, 188 KB), images/CAM-MODE-02_photo_1.0x_100pct_corner.jpg (960 x 1024 px, 186 KB)
- **Full-size files:** CAM-MODE-02_photo_1.0x.jpg (960 x 1280 px, 223 KB, JPG)

#### CAM-MODE-03: Pro mode takes a photo

- **Status:** Fail, 34878 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:04:46
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Pro; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Pro 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Pro photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Pro at 1x: 1.2 MP photo, saved in 32275 ms, brightness 100, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 0 ms; shutter to frames 8377 ms; shutter to saved 32275 ms; merge 21809 ms; save 1350 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 100; contrast std 47.65; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.02; shutter to saved ms 32275; silent 0; memory java mb 77.45; memory java change mb 52.52; memory native mb 94.21; memory native change mb 29.24; screen frames 1368; screen dropped frames 702; screen longest frame ms 267
- **Problem:** Took 32275 ms to save, over twice the 1000 ms limit
- **Remark:** Saved as JPEG
- **Remark:** SMART 4 frames
- **Remark:** Noise 47.6
- **Remark:** Stage, [Stack] SMART steps: load 16714 ms, add 3182 ms, waited 14301 ms, finish 3129 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 21809 ms, encode and save 1350 ms, peak heap 80 MB of 576 MB, native 98 MB
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 8377 ms, finished in 23334 ms (merge 21809 ms, save 1350 ms)
- **Pictures:** images/CAM-MODE-03_pro_1.0x.jpg (768 x 1024 px, 87 KB), images/CAM-MODE-03_pro_1.0x_100pct_centre.jpg (960 x 1024 px, 189 KB), images/CAM-MODE-03_pro_1.0x_100pct_corner.jpg (960 x 1024 px, 187 KB)
- **Full-size files:** CAM-MODE-03_pro_1.0x.jpg (960 x 1280 px, 224 KB, JPG)

#### CAM-MODE-04: Night mode takes a photo

- **Status:** Skipped, 4 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:05:21
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Night; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Night 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Night photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Night isn't offered on this phone
- **Measured:** memory java mb 77.48; memory java change mb 0; memory native mb 94.22; memory native change mb -0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The phone lacks what Night needs

#### CAM-MODE-05: Portrait mode takes a photo

- **Status:** Skipped, 30 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:05:21
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Portrait; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Portrait 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Portrait photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Portrait isn't offered on this phone
- **Measured:** memory java mb 77.55; memory java change mb 0; memory native mb 94.22; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The phone lacks what Portrait needs

#### CAM-MODE-06: Beauty mode takes a photo

- **Status:** Fail, 80620 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:05:21
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Beauty; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Beauty 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Beauty photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Beauty at 1x: 1.2 MP photo, saved in 76906 ms, brightness 101, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 1 ms; shutter to frames 25757 ms; shutter to saved 76906 ms; merge 33207 ms; save 2312 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.61; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.02; shutter to saved ms 76906; silent 0; memory java mb 43.41; memory java change mb -34.16; memory native mb 314; memory native change mb 220; screen frames 3714; screen dropped frames 1118; screen longest frame ms 1333
- **Problem:** Took 76906 ms to save, over twice the 3000 ms limit
- **Remark:** Saved as JPEG
- **Remark:** No face found: saved without retouch; SMART 4 frames
- **Remark:** Noise 47.6
- **Remark:** Stage, [Stack] SMART steps: load 25106 ms, add 5205 ms, waited 20931 ms, finish 3601 ms, 2 frames reused
- **Remark:** Stage, [Stack] SMART timings: merge 33207 ms, encode and save 2312 ms, peak heap 91 MB of 576 MB, native 116 MB
- **Remark:** Stage, [CameraEngine] Photo SMART 4 frames: frames in 25757 ms, finished in 51009 ms (merge 33207 ms, save 2312 ms, look 15273 ms)
- **Pictures:** images/CAM-MODE-06_beauty_1.0x.jpg (768 x 1024 px, 87 KB), images/CAM-MODE-06_beauty_1.0x_100pct_centre.jpg (960 x 1024 px, 188 KB), images/CAM-MODE-06_beauty_1.0x_100pct_corner.jpg (960 x 1024 px, 186 KB)
- **Full-size files:** CAM-MODE-06_beauty_1.0x.jpg (960 x 1280 px, 224 KB, JPG)

#### CAM-MODE-07: RAW HDR mode takes a photo

- **Status:** Fail, 5147 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:42
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode RAW HDR; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to RAW HDR 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A RAW HDR photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** RAW HDR at 1x: no photo, The RAW burst could not be captured
- **Timings:** bind 1160 ms; zoom apply 0 ms; shutter to saved 2973 ms; merge 33207 ms; save 2312 ms
- **Measured:** silent 0; memory java mb 48.01; memory java change mb 4.56; memory native mb 325; memory native change mb 10.78; screen frames 35; screen dropped frames 233; screen longest frame ms 983
- **Problem:** No photo: The RAW burst could not be captured
- **Problem:** The app logged 1 error during this case and carried on: [CameraEngine] RAW burst frame failed (code 1) | androidx.camera.core.ImageCaptureException: Image with an unsupported format was used
- **Remark:** App log, error: [CameraEngine] RAW burst frame failed (code 1) | androidx.camera.core.ImageCaptureException: Image with an unsupported format was used

#### CAM-ZOOM-01: Photo at 0.6x

- **Status:** Skipped, 61 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:47
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 0.6x
- **Steps:** 1. Switch to Photo 2. Set zoom to 0.6x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 0.6x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 48.07; memory java change mb 0.033; memory native mb 325; memory native change mb 0.010; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 0.6x is outside it

#### CAM-ZOOM-02: Photo at 1x

- **Status:** Fail, 7834 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:47
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 1x
- **Steps:** 1. Switch to Photo 2. Set zoom to 1x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 1x from the right lens
- **Actual:** Photo at 1x: 1.2 MP photo, saved in 3593 ms, brightness 101, 0.0% clipped
- **Timings:** bind 1748 ms; zoom apply 1 ms; shutter to frames 2280 ms; shutter to saved 3593 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.61; saturation 0.300; clip high pct 0; clip low pct 0; sharpness 4.03; shutter to saved ms 3593; silent 0; memory java mb 46.58; memory java change mb -1.53; memory native mb 332; memory native change mb 7.37; screen frames 166; screen dropped frames 288; screen longest frame ms 833
- **Problem:** Took 3593 ms to save, over twice the 1000 ms limit
- **Remark:** Saved as JPEG
- **Remark:** JPEG
- **Remark:** Noise 47.6
- **Remark:** Stage, [CameraEngine] Saved file:///data/user/0/com.presetcam.debug/cache/raw_stack/333410499448/frame_0.jpg in 4373 ms (lag 2176 ms)
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/25 in 2252 ms (lag 1860 ms)
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 2279 ms, finished in 1281 ms (look 1246 ms)
- **Pictures:** images/CAM-ZOOM-02_photo_1.0x.jpg (768 x 1024 px, 87 KB), images/CAM-ZOOM-02_photo_1.0x_100pct_centre.jpg (960 x 1024 px, 185 KB), images/CAM-ZOOM-02_photo_1.0x_100pct_corner.jpg (960 x 1024 px, 183 KB)
- **Full-size files:** CAM-ZOOM-02_photo_1.0x.jpg (960 x 1280 px, 220 KB, JPG)

#### CAM-ZOOM-03: Photo at 2x

- **Status:** Skipped, 1 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 2x
- **Steps:** 1. Switch to Photo 2. Set zoom to 2x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 2x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.61; memory java change mb 0; memory native mb 332; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 2x is outside it

#### CAM-ZOOM-04: Photo at 3x

- **Status:** Skipped, 14 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 3x
- **Steps:** 1. Switch to Photo 2. Set zoom to 3x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 3x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.64; memory java change mb 0.033; memory native mb 332; memory native change mb 0.003; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 3x is outside it

#### CAM-ZOOM-05: Photo at 5x

- **Status:** Skipped, 5 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 5x
- **Steps:** 1. Switch to Photo 2. Set zoom to 5x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 5x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.67; memory java change mb 0; memory native mb 332; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 5x is outside it

#### CAM-ZOOM-06: Photo at 10x

- **Status:** Skipped, 4 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 10x
- **Steps:** 1. Switch to Photo 2. Set zoom to 10x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 10x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.71; memory java change mb 0; memory native mb 332; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 10x is outside it

#### CAM-ZOOM-07: Photo at 30x

- **Status:** Skipped, 3 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 30x
- **Steps:** 1. Switch to Photo 2. Set zoom to 30x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 30x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.74; memory java change mb 0; memory native mb 332; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 30x is outside it

#### CAM-ZOOM-08: Photo at 100x

- **Status:** Skipped, 3 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 100x
- **Steps:** 1. Switch to Photo 2. Set zoom to 100x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 100x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.81; memory java change mb 0; memory native mb 332; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 100x is outside it

#### CAM-RAWZ-01: RAW HDR at 3x

- **Status:** Skipped, 64 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode RAW HDR; zoom 3x
- **Steps:** 1. Switch to RAW HDR 2. Set zoom to 3x 3. Press the shutter 4. Check the merged photo
- **Expected:** The RAW burst is merged into a clean photo at 3x
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.84; memory java change mb 0.033; memory native mb 332; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 3x is outside it

#### CAM-RAWZ-02: RAW HDR at 5x

- **Status:** Skipped, 8 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode RAW HDR; zoom 5x
- **Steps:** 1. Switch to RAW HDR 2. Set zoom to 5x 3. Press the shutter 4. Check the merged photo
- **Expected:** The RAW burst is merged into a clean photo at 5x
- **Actual:** This phone's zoom runs from 1x to 1x
- **Measured:** memory java mb 46.87; memory java change mb 0; memory native mb 332; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 5x is outside it

#### CAM-FRONT-01: Front camera takes a selfie

- **Status:** Fail, 9089 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:06:56
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Photo; lens front
- **Steps:** 1. Switch to the front camera 2. Switch to Photo 3. Press the shutter 4. Switch back to the back camera
- **Expected:** A selfie is saved and the camera returns to the back lens
- **Actual:** Front camera: no photo, The camera is restarting. Take the photo again in a moment
- **Timings:** bind 0 ms; zoom apply 204 ms; shutter to saved 6659 ms
- **Measured:** silent 0; memory java mb 24.25; memory java change mb -22.69; memory native mb 320; memory native change mb -12.45; screen frames 379; screen dropped frames 141; screen longest frame ms 517
- **Problem:** No photo: The camera is restarting. Take the photo again in a moment
- **Remark:** App log, warn: [CameraEngine] Camera state CLOSING error=4 STREAM_CONFIG
- **Remark:** App log, warn: [CameraEngine] Camera refused to stream lens=4 uhdr=false gpu=false fmt=JPEG; retrying the same configuration in 300 ms
- **Remark:** App log, warn: [CameraEngine] Camera state CLOSING error=4 STREAM_CONFIG
- **Remark:** App log, warn: [CameraEngine] Camera refused lens=4 uhdr=false gpu=false fmt=JPEG twice in a row; gave up on it until another configuration streams, switching to one it accepts
- **Remark:** App log, warn: [CameraViewModel] Viewfinder stalled for 3501 ms; rebinding the camera
- **Remark:** App log, warn: [CameraEngine] Camera state PENDING_OPEN error=4 STREAM_CONFIG
- **Remark:** App log, warn: [CameraEngine] Camera still not open after 4000 ms
- **Remark:** App log, warn: [CameraEngine] Capture not sent: the camera reports an error and is not open

#### CAM-SWITCH-01: Mode switching speed

- **Status:** Pass, 2020 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:05
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Switch through every mode on the strip 2. Time how long each switch takes until the camera is ready again
- **Expected:** Every switch is ready in under 1.2 s
- **Actual:** 7 switches, 255 ms on average, slowest raw_hdr at 479 ms
- **Timings:** to beauty 224 ms; to auto 20 ms; to photo 377 ms; to video 378 ms; to pro 289 ms; to pro video 19 ms; to raw hdr 479 ms
- **Measured:** average ms 255; switches 7; memory java mb 38.91; memory java change mb 14.63; memory native mb 324; memory native change mb 4.22; screen frames 10; screen dropped frames 105; screen longest frame ms 450
- **Remark:** App log, warn: [CameraEngine] Using fallback without lens lock 4
- **Remark:** App log, warn: [CameraEngine] Camera refused to stream lens=4 uhdr=false gpu=false fmt=JPEG; retrying the same configuration in 300 ms
- **Remark:** App log, warn: [CameraEngine] Camera refused to stream lens=auto uhdr=false gpu=false fmt=JPEG; retrying the same configuration in 300 ms
- **Remark:** App log, warn: [CameraEngine] Camera state CLOSING error=4 STREAM_CONFIG

#### CAM-VID-01: Video records a clip

- **Status:** Fail, 4795 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:07
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Video; length 3 s
- **Steps:** 1. Switch to Video 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Video: clip saved, started in 99 ms, saved 46 ms after stop
- **Timings:** start recording 99 ms; stop to saved 46 ms
- **Measured:** silent 0; start recording ms 99; stop to saved ms 46; memory java mb 24.54; memory java change mb -14.37; memory native mb 316; memory native change mb -8.24; screen frames 24; screen dropped frames 257; screen longest frame ms 350
- **Problem:** The app logged 1 error during this case and carried on: [CameraEngine] Recording finalized with error 8 (no valid data) after 0.0 s, stopped by shutter button | java.lang.RuntimeException: Recording was stopped before any data could be produced.
- **Remark:** Recorded 3 s; the recorder reported the file finished
- **Remark:** App log, warn: [CameraViewModel] Viewfinder stalled for 10569 ms; rebinding the camera
- **Remark:** App log, error: [CameraEngine] Recording finalized with error 8 (no valid data) after 0.0 s, stopped by shutter button | java.lang.RuntimeException: Recording was stopped before any data could be produced.

#### CAM-VID-02: Pro video records a clip

- **Status:** Pass, 6138 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:12
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Pro video; length 3 s
- **Steps:** 1. Switch to Pro video 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Pro video: clip saved, started in 29 ms, saved 1341 ms after stop
- **Timings:** start recording 29 ms; stop to saved 1341 ms
- **Measured:** silent 0; start recording ms 29; stop to saved ms 1341; memory java mb 30.15; memory java change mb 5.57; memory native mb 317; memory native change mb 0.937; screen frames 61; screen dropped frames 301; screen longest frame ms 400
- **Remark:** Recorded 3 s; the recorder reported the file finished

#### CAM-VID-03: Slow motion records a clip

- **Status:** Skipped, 66 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:18
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Slow motion; length 3 s
- **Steps:** 1. Switch to Slow motion 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Slow motion isn't offered on this phone
- **Measured:** memory java mb 30.18; memory java change mb 0; memory native mb 317; memory native change mb -0.001; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The phone lacks what Slow motion needs

#### CAM-PANO-01: Panorama is offered

- **Status:** Pass, 57 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:18
- **Kind:** Functional; severity if it fails: P3 cosmetic
- **Config:** mode Panorama
- **Steps:** 1. Check Panorama is on the mode strip and can be selected
- **Expected:** Panorama can be selected; the sweep itself needs the phone to turn, so it is left for a hand test
- **Actual:** Panorama is on the mode strip
- **Measured:** memory java mb 30.25; memory java change mb 0; memory native mb 317; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** The sweep needs the phone to turn: test it by hand

#### PRO-LIVE-01: Pro: ISO 200 to 800 shows at once

- **Status:** Pass, 1719 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:18
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change ISO 200 to 800
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: ISO 200 to 800 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 33.21; memory java change mb 2.93; memory native mb 330; memory native change mb 13.26; screen frames 21; screen dropped frames 83; screen longest frame ms 400
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-02: Pro: Shutter 1/100 to 1/30 s shows at once

- **Status:** Pass, 935 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:20
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change Shutter 1/100 to 1/30 s
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Shutter 1/100 to 1/30 s 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 33.48; memory java change mb 0.274; memory native mb 331; memory native change mb 0.845; screen frames 33; screen dropped frames 19; screen longest frame ms 150
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-03: Pro: ISO and shutter together (ISO 1600, 1/500 s) shows at once

- **Status:** Pass, 928 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:21
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change ISO and shutter together (ISO 1600, 1/500 s)
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: ISO and shutter together (ISO 1600, 1/500 s) 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 33.78; memory java change mb 0.229; memory native mb 331; memory native change mb 0.075; screen frames 36; screen dropped frames 19; screen longest frame ms 133
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-04: Pro: A quick turn through eight ISO stops shows at once

- **Status:** Pass, 1675 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:22
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** mode Pro; change A quick turn through eight ISO stops
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: A quick turn through eight ISO stops 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 34.48; memory java change mb 0.668; memory native mb 331; memory native change mb 0.170; screen frames 43; screen dropped frames 44; screen longest frame ms 317
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-05: Pro: EV +1 with the shutter on Auto shows at once

- **Status:** Pass, 999 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:23
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change EV +1 with the shutter on Auto
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: EV +1 with the shutter on Auto 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 1 ms (target 200 ms)
- **Timings:** viewfinder 1 ms
- **Measured:** ms 1; target ms 200; limit ms 500; viewfinder ms 1; iso 200; shutter ms 10; focus diopters 2; memory java mb 34.79; memory java change mb 0.307; memory native mb 331; memory native change mb -0.405; screen frames 28; screen dropped frames 21; screen longest frame ms 133
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-06: Pro: Shutter 1/125 to 1/250 s with ISO on Auto shows at once

- **Status:** Pass, 933 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:24
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change Shutter 1/125 to 1/250 s with ISO on Auto
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Shutter 1/125 to 1/250 s with ISO on Auto 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 1 ms (target 200 ms)
- **Timings:** viewfinder 1 ms
- **Measured:** ms 1; target ms 200; limit ms 500; viewfinder ms 1; iso 200; shutter ms 10; focus diopters 2; memory java mb 35.01; memory java change mb 0.197; memory native mb 331; memory native change mb 0.070; screen frames 31; screen dropped frames 23; screen longest frame ms 150
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-07: Pro: ISO change at a 1/4 s shutter shows at once

- **Status:** Pass, 923 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:25
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change ISO change at a 1/4 s shutter
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: ISO change at a 1/4 s shutter 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 4 ms (target 200 ms)
- **Timings:** viewfinder 4 ms
- **Measured:** ms 4; target ms 200; limit ms 500; viewfinder ms 4; iso 200; shutter ms 10; focus diopters 2; memory java mb 35.32; memory java change mb 0.307; memory native mb 331; memory native change mb 0.164; screen frames 33; screen dropped frames 21; screen longest frame ms 183
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-08: Pro: Manual focus to 50 cm shows at once

- **Status:** Fail, 5956 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:26
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change Manual focus to 50 cm
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Manual focus to 50 cm 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Pro: Manual focus to 50 cm shows at once: focus 0.1 D never showed in the viewfinder
- **Measured:** iso 200; shutter ms 10; focus diopters 2; memory java mb 36.98; memory java change mb 1.63; memory native mb 332; memory native change mb 1.27; screen frames 223; screen dropped frames 135; screen longest frame ms 383
- **Problem:** Not shown after 5 s (turned 8 ms after the first stop)
- **Remark:** Frames ran at: ISO 200, 1/100 s, focus 2.0 D

#### PRO-LIVE-09: Pro: Back to Auto shows at once

- **Status:** Pass, 914 ms
- **Area:** Camera modes and zoom
- **Started:** 2026-12-28 16:07:32
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** mode Pro; change Back to Auto
- **Steps:** 1. Open Pro and set the starting values 2. Turn the dial: Back to Auto 3. Time until the viewfinder's frames run at the new values
- **Expected:** The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro
- **Actual:** Viewfinder shows auto exposure: 0 ms (target 200 ms)
- **Timings:** viewfinder 0 ms
- **Measured:** ms 0; target ms 200; limit ms 500; viewfinder ms 0; iso 200; shutter ms 10; focus diopters 2; memory java mb 37.32; memory java change mb 0.307; memory native mb 332; memory native change mb -0.468; screen frames 33; screen dropped frames 22; screen longest frame ms 233
- **Remark:** Frames ran at ISO 200, 1/100 s, focus 2.0 D

### Presets

#### PRE-CHK-01: Daily: settings work on this phone

- **Status:** Pass, 29 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:33
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Daily: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 37.42; memory java change mb 0.066; memory native mb 332; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-01: Daily: colour on the sample photos

- **Status:** Pass, 1722 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Daily: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 43.92; memory java change mb 6.50; memory native mb 314; memory native change mb -17.58; screen frames 30; screen dropped frames 12; screen longest frame ms 200
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-01_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-02: Daylight RAW: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:35
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Daylight RAW: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 44.06; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera has no Daylight white balance, so it is automatic

#### PRE-RND-02: Daylight RAW: colour on the sample photos

- **Status:** Pass, 343 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Daylight RAW: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 40.38; memory java change mb -3.71; memory native mb 314; memory native change mb 0.030; screen frames 15; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-02_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-03: Portrait 3x: settings work on this phone

- **Status:** Pass, 6 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:35
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Portrait 3x: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 40.51; memory java change mb 0.098; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Portrait processing isn't offered on this camera, so a standard photo is taken
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-03: Portrait 3x: colour on the sample photos

- **Status:** Pass, 394 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Portrait 3x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 40.42; memory java change mb -0.094; memory native mb 314; memory native change mb -0.039; screen frames 15; screen dropped frames 4; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-03_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-04: Night: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:36
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 40.51; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Night processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-04: Night: colour on the sample photos

- **Status:** Pass, 375 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 45.84; memory java change mb 5.29; memory native mb 314; memory native change mb 0.003; screen frames 18; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-04_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-05: Tripod night RAW: settings work on this phone

- **Status:** Pass, 5 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:36
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Tripod night RAW: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 45.97; memory java change mb 0.098; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-05: Tripod night RAW: colour on the sample photos

- **Status:** Pass, 367 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Tripod night RAW: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 43.90; memory java change mb -2.07; memory native mb 314; memory native change mb -0.198; screen frames 15; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-05_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-06: Action: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:37
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Action: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 44.03; memory java change mb 0.098; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-06: Action: colour on the sample photos

- **Status:** Pass, 368 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Action: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 48.34; memory java change mb 4.30; memory native mb 314; memory native change mb -0.050; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-06_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-07: Zoom 5x: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:37
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Zoom 5x: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 48.47; memory java change mb 0.098; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 5x is outside this camera's range, so 1x is used

#### PRE-RND-07: Zoom 5x: colour on the sample photos

- **Status:** Pass, 352 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Zoom 5x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 51.83; memory java change mb 3.36; memory native mb 314; memory native change mb -0.003; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-07_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-08: Video 4K30: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:37
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Video 4K30: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 51.96; memory java change mb 0.098; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-08: Video 4K30: colour on the sample photos

- **Status:** Pass, 362 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Video 4K30: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 43.79; memory java change mb -8.17; memory native mb 314; memory native change mb 0.001; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-08_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-09: Golden hour: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:38
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Golden hour: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 43.92; memory java change mb 0.098; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera has no Daylight white balance, so it is automatic

#### PRE-RND-09: Golden hour: colour on the sample photos

- **Status:** Pass, 1622 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Golden hour: 5 of 5 pictures fine (chart: change 14.4, brightness 125 to 131, contrast 74 to 74, saturation 0.18 to 0.30)
- **Timings:** render chart 227 ms; render astronaut 378 ms; render coffee 262 ms; render chelsea 192 ms; render rocket 266 ms
- **Measured:** chart change rmse 14.41; chart mean luma before 125; chart mean luma after 131; chart contrast before 73.52; chart contrast after 74.04; chart saturation before 0.183; chart saturation after 0.298; chart warmth shift 23.50; chart clip high before pct 0.063; chart clip high after pct 0.355; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 92.36; chart shadow detail kept pct 99.34; chart ramp step before 1.00; chart ramp step after 1.30; chart skin hue drift deg 0.597; astronaut change rmse 10.37; astronaut mean luma before 113; astronaut mean luma after 120; astronaut contrast before 75.37; astronaut contrast after 77.55; astronaut saturation before 0.357; astronaut saturation after 0.402; astronaut warmth shift 14.28; astronaut clip high before pct 0.861; astronaut clip high after pct 1.04; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.49; coffee change rmse 11.23; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 60.04; coffee saturation before 0.727; coffee saturation after 0.743; coffee warmth shift 14.75; coffee clip high before pct 0.270; coffee clip high after pct 0.022; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.100; chelsea change rmse 12.54; chelsea mean luma before 117; chelsea mean luma after 129; chelsea contrast before 32.14; chelsea contrast after 34.03; chelsea saturation before 0.432; chelsea saturation after 0.446; chelsea warmth shift 9.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.974; rocket change rmse 7.38; rocket mean luma before 56.39; rocket mean luma after 60.66; rocket contrast before 32.30; rocket contrast after 33.64; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift 13.58; rocket clip high before pct 0.298; rocket clip high after pct 0.344; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.370; speed mp per s 0.680; memory java mb 56.01; memory java change mb 12.09; memory native mb 314; memory native change mb -0.004; screen frames 92; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Look Golden hour, filter strength 60.00%, skin protection on
- **Pictures:** images/PRE-RND-09_results.png (1109 x 160 px, 327 KB)

#### PRE-CHK-10: Landscape: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:39
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Landscape: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 56.16; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-10: Landscape: colour on the sample photos

- **Status:** Pass, 376 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Landscape: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 53.83; memory java change mb -2.33; memory native mb 314; memory native change mb -0.012; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-10_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-11: Architecture 0.6x: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:40
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Architecture 0.6x: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 53.96; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 0.6x is outside this camera's range, so 1x is used

#### PRE-RND-11: Architecture 0.6x: colour on the sample photos

- **Status:** Pass, 375 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Architecture 0.6x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 44.00; memory java change mb -9.95; memory native mb 314; memory native change mb -0.029; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-11_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-12: Portrait 3x warm: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:40
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Portrait 3x warm: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 44.14; memory java change mb 0.098; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-12: Portrait 3x warm: colour on the sample photos

- **Status:** Pass, 2933 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Portrait 3x warm: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 432 ms; render astronaut 775 ms; render coffee 506 ms; render chelsea 390 ms; render rocket 513 ms
- **Measured:** chart change rmse 18.87; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.05; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.91; chart clip high before pct 0.063; chart clip high after pct 0.007; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 85.85; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 14.00; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.78; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 13.85; astronaut clip high before pct 0.861; astronaut clip high after pct 0.320; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.52; coffee change rmse 13.39; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.35; coffee saturation before 0.727; coffee saturation after 0.683; coffee warmth shift 7.32; coffee clip high before pct 0.270; coffee clip high after pct 0.327; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.509; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.63; rocket mean luma before 56.39; rocket mean luma after 66.46; rocket contrast before 32.30; rocket contrast after 30.55; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.70; rocket clip high before pct 0.298; rocket clip high after pct 0.295; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.342; memory java mb 36.32; memory java change mb -7.81; memory native mb 314; memory native change mb 0.018; screen frames 170; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Look Warm film, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-12_results.png (1109 x 160 px, 345 KB)

#### PRE-CHK-13: Food: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Food: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 36.46; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 2x is outside this camera's range, so 1x is used

#### PRE-RND-13: Food: colour on the sample photos

- **Status:** Pass, 1648 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:43
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Food: 5 of 5 pictures fine (chart: change 20.1, brightness 125 to 134, contrast 74 to 79, saturation 0.18 to 0.30)
- **Timings:** render chart 228 ms; render astronaut 402 ms; render coffee 255 ms; render chelsea 195 ms; render rocket 261 ms
- **Measured:** chart change rmse 20.15; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 79.28; chart saturation before 0.183; chart saturation after 0.303; chart warmth shift 21.74; chart clip high before pct 0.063; chart clip high after pct 5.96; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 66.48; chart shadow detail kept pct 87.03; chart ramp step before 1.00; chart ramp step after 1.70; chart skin hue drift deg 1.15; astronaut change rmse 17.25; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.94; astronaut saturation before 0.357; astronaut saturation after 0.407; astronaut warmth shift 15.20; astronaut clip high before pct 0.861; astronaut clip high after pct 6.84; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 1.05; coffee change rmse 20.15; coffee mean luma before 98.31; coffee mean luma after 115; coffee contrast before 58.28; coffee contrast after 64.39; coffee saturation before 0.727; coffee saturation after 0.762; coffee warmth shift 23.67; coffee clip high before pct 0.270; coffee clip high after pct 7.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.567; chelsea change rmse 23.95; chelsea mean luma before 117; chelsea mean luma after 140; chelsea contrast before 32.14; chelsea contrast after 37.77; chelsea saturation before 0.432; chelsea saturation after 0.453; chelsea warmth shift 16.13; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.30; rocket change rmse 8.55; rocket mean luma before 56.39; rocket mean luma after 56.68; rocket contrast before 32.30; rocket contrast after 38.04; rocket saturation before 0.623; rocket saturation after 0.680; rocket warmth shift -3.12; rocket clip high before pct 0.298; rocket clip high after pct 0.836; rocket clip low before pct 0.090; rocket clip low after pct 0.074; rocket skin hue drift deg 0.169; speed mp per s 0.671; memory java mb 48.51; memory java change mb 12.05; memory native mb 314; memory native change mb -0.002; screen frames 94; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** 6.0% more of the picture reaches full brightness in one colour channel
- **Remark:** 7.4% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Fresh food, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-13_results.png (1109 x 160 px, 334 KB)

#### PRE-CHK-14: Close-up / macro: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:45
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Close-up / macro: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 48.64; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-14: Close-up / macro: colour on the sample photos

- **Status:** Pass, 378 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Close-up / macro: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 51.02; memory java change mb 2.38; memory native mb 314; memory native change mb -0.002; screen frames 16; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-14_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-15: Concert: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:45
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Concert: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 51.16; memory java change mb 0.066; memory native mb 314; memory native change mb 0.007; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 2x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-15: Concert: colour on the sample photos

- **Status:** Pass, 389 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Concert: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 44.04; memory java change mb -7.11; memory native mb 314; memory native change mb -0.024; screen frames 17; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-15_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-16: Kids & pets: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:46
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Kids & pets: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 44.17; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-16: Kids & pets: colour on the sample photos

- **Status:** Pass, 368 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Kids & pets: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 36.33; memory java change mb -7.87; memory native mb 314; memory native change mb 0.040; screen frames 18; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-16_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-17: Night city: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:46
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge SMART; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night city: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 36.46; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-17: Night city: colour on the sample photos

- **Status:** Pass, 1632 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge SMART; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night city: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 225 ms; render astronaut 393 ms; render coffee 258 ms; render chelsea 197 ms; render rocket 257 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 77.99; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.54; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.79; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.11; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.51; astronaut clip high before pct 0.861; astronaut clip high after pct 0.003; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.09; coffee mean luma before 98.31; coffee mean luma after 84.17; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.21; coffee clip high before pct 0.270; coffee clip high after pct 0.036; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.960; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.46; rocket contrast before 32.30; rocket contrast after 31.94; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.49; rocket clip high before pct 0.298; rocket clip high after pct 0.310; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.676; memory java mb 40.83; memory java change mb 4.37; memory native mb 314; memory native change mb -0.004; screen frames 92; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Night tungsten, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-17_results.png (1109 x 160 px, 324 KB)

#### PRE-CHK-18: Selfie natural: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:48
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie natural: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 40.93; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-18: Selfie natural: colour on the sample photos

- **Status:** Pass, 354 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:48
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie natural: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 31.79; memory java change mb -9.17; memory native mb 314; memory native change mb -0.018; screen frames 17; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-18_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-19: Selfie bright: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:48
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie bright: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 31.93; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-19: Selfie bright: colour on the sample photos

- **Status:** Pass, 1713 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:49
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie bright: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 298 ms; render astronaut 410 ms; render coffee 259 ms; render chelsea 193 ms; render rocket 260 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.665; memory java mb 50.00; memory java change mb 14.13; memory native mb 315; memory native change mb 0.151; screen frames 188; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-19_results.png (1109 x 160 px, 331 KB)

#### PRE-CHK-20: Selfie warm glow: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:51
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie warm glow: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 50.14; memory java change mb 0.066; memory native mb 315; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-20: Selfie warm glow: colour on the sample photos

- **Status:** Pass, 1604 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:51
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie warm glow: 5 of 5 pictures fine (chart: change 24.0, brightness 125 to 134, contrast 74 to 74, saturation 0.18 to 0.36)
- **Timings:** render chart 219 ms; render astronaut 391 ms; render coffee 255 ms; render chelsea 198 ms; render rocket 247 ms
- **Measured:** chart change rmse 24.01; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 74.48; chart saturation before 0.183; chart saturation after 0.362; chart warmth shift 39.17; chart clip high before pct 0.063; chart clip high after pct 5.48; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 86.95; chart shadow detail kept pct 98.76; chart ramp step before 1.00; chart ramp step after 1.51; chart skin hue drift deg 0.924; astronaut change rmse 17.27; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 79.09; astronaut saturation before 0.357; astronaut saturation after 0.431; astronaut warmth shift 23.81; astronaut clip high before pct 0.861; astronaut clip high after pct 3.94; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.09; coffee change rmse 18.71; coffee mean luma before 98.31; coffee mean luma after 114; coffee contrast before 58.28; coffee contrast after 61.31; coffee saturation before 0.727; coffee saturation after 0.753; coffee warmth shift 24.58; coffee clip high before pct 0.270; coffee clip high after pct 3.86; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.145; chelsea change rmse 20.89; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 35.31; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 16.47; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.33; rocket change rmse 12.30; rocket mean luma before 56.39; rocket mean luma after 63.51; rocket contrast before 32.30; rocket contrast after 34.58; rocket saturation before 0.623; rocket saturation after 0.429; rocket warmth shift 22.64; rocket clip high before pct 0.298; rocket clip high after pct 0.663; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.336; speed mp per s 0.684; memory java mb 54.34; memory java change mb 4.21; memory native mb 315; memory native change mb -0.000; screen frames 92; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 3.1% more of the picture reaches full brightness in one colour channel
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Golden hour, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-20_results.png (1109 x 160 px, 328 KB)

#### PRE-CHK-21: Selfie portrait: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:52
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie portrait: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 54.47; memory java change mb 0.066; memory native mb 315; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Portrait processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-21: Selfie portrait: colour on the sample photos

- **Status:** Pass, 394 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:52
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie portrait: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 44.87; memory java change mb -9.63; memory native mb 314; memory native change mb -0.519; screen frames 17; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-21_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-22: Selfie beauty: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:53
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie beauty: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.00; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-22: Selfie beauty: colour on the sample photos

- **Status:** Pass, 1607 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:53
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie beauty: 5 of 5 pictures fine (chart: change 21.6, brightness 125 to 139, contrast 74 to 71, saturation 0.18 to 0.22)
- **Timings:** render chart 230 ms; render astronaut 390 ms; render coffee 248 ms; render chelsea 190 ms; render rocket 247 ms
- **Measured:** chart change rmse 21.59; chart mean luma before 125; chart mean luma after 139; chart contrast before 73.52; chart contrast after 70.90; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift 17.50; chart clip high before pct 0.063; chart clip high after pct 0.353; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 66.70; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.648; astronaut change rmse 21.28; astronaut mean luma before 113; astronaut mean luma after 132; astronaut contrast before 75.37; astronaut contrast after 75.24; astronaut saturation before 0.357; astronaut saturation after 0.333; astronaut warmth shift 11.25; astronaut clip high before pct 0.861; astronaut clip high after pct 4.46; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.361; coffee change rmse 27.11; coffee mean luma before 98.31; coffee mean luma after 124; coffee contrast before 58.28; coffee contrast after 56.65; coffee saturation before 0.727; coffee saturation after 0.642; coffee warmth shift 10.44; coffee clip high before pct 0.270; coffee clip high after pct 4.42; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.41; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.29; rocket mean luma before 56.39; rocket mean luma after 70.73; rocket contrast before 32.30; rocket contrast after 34.14; rocket saturation before 0.623; rocket saturation after 0.507; rocket warmth shift 6.67; rocket clip high before pct 0.298; rocket clip high after pct 0.646; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.136; speed mp per s 0.695; memory java mb 36.93; memory java change mb -8.10; memory native mb 314; memory native change mb 0.009; screen frames 89; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.1% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Soft glow, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-22_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-23: Selfie night: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:54
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie night: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 37.07; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: Night processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-23: Selfie night: colour on the sample photos

- **Status:** Pass, 346 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:54
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie night: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 49.51; memory java change mb 12.41; memory native mb 314; memory native change mb -0.002; screen frames 16; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-23_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-24: Reels 1080p: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:55
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Reels 1080p: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 49.64; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-24: Reels 1080p: colour on the sample photos

- **Status:** Pass, 1621 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Reels 1080p: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 219 ms; render astronaut 387 ms; render coffee 269 ms; render chelsea 190 ms; render rocket 261 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.674; memory java mb 37.06; memory java change mb -12.62; memory native mb 314; memory native change mb -0.024; screen frames 91; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-24_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-25: Vlog selfie: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:56
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vlog selfie: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 37.19; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-25: Vlog selfie: colour on the sample photos

- **Status:** Pass, 1611 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:56
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vlog selfie: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 221 ms; render astronaut 382 ms; render coffee 259 ms; render chelsea 194 ms; render rocket 255 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.685; memory java mb 44.86; memory java change mb 7.63; memory native mb 314; memory native change mb 0.018; screen frames 91; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-25_results.png (1109 x 160 px, 331 KB)

#### PRE-CHK-26: Cinematic 24: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:58
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic 24: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 44.99; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-26: Cinematic 24: colour on the sample photos

- **Status:** Pass, 1652 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:07:58
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic 24: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 121, contrast 74 to 79, saturation 0.18 to 0.35)
- **Timings:** render chart 223 ms; render astronaut 373 ms; render coffee 254 ms; render chelsea 200 ms; render rocket 272 ms
- **Measured:** chart change rmse 21.52; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 78.88; chart saturation before 0.183; chart saturation after 0.348; chart warmth shift -6.27; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 77.72; chart shadow detail kept pct 57.70; chart ramp step before 1.00; chart ramp step after 1.65; chart skin hue drift deg 0.633; astronaut change rmse 14.29; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 80.87; astronaut saturation before 0.357; astronaut saturation after 0.420; astronaut warmth shift 10.52; astronaut clip high before pct 0.861; astronaut clip high after pct 0.567; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.00; coffee change rmse 12.16; coffee mean luma before 98.31; coffee mean luma after 97.98; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.768; coffee warmth shift 4.72; coffee clip high before pct 0.270; coffee clip high after pct 1.06; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.82; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.01; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.02; rocket change rmse 30.95; rocket mean luma before 56.39; rocket mean luma after 36.03; rocket contrast before 32.30; rocket contrast after 34.29; rocket saturation before 0.623; rocket saturation after 0.872; rocket warmth shift 8.55; rocket clip high before pct 0.298; rocket clip high after pct 0.469; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.19; speed mp per s 0.679; memory java mb 51.71; memory java change mb 6.69; memory native mb 314; memory native change mb -0.002; screen frames 92; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Remark:** Look Teal & orange, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-26_results.png (1109 x 160 px, 323 KB)

#### PRE-CHK-27: Cinematic flat: settings work on this phone

- **Status:** Pass, 6 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:00
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic flat: works, with 5 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 5; memory java mb 51.84; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera can't record HDR (HLG) video, so it records standard video
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-27: Cinematic flat: colour on the sample photos

- **Status:** Pass, 1671 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:00
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic flat: 5 of 5 pictures fine (chart: change 22.2, brightness 125 to 125, contrast 74 to 53, saturation 0.18 to 0.14)
- **Timings:** render chart 254 ms; render astronaut 373 ms; render coffee 250 ms; render chelsea 201 ms; render rocket 286 ms
- **Measured:** chart change rmse 22.22; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 52.90; chart saturation before 0.183; chart saturation after 0.136; chart warmth shift -3.32; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.63; chart shadow detail kept pct 80.21; chart ramp step before 1.00; chart ramp step after 0.966; chart skin hue drift deg 0.239; astronaut change rmse 23.68; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 53.84; astronaut saturation before 0.357; astronaut saturation after 0.240; astronaut warmth shift -12.73; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.104; coffee change rmse 24.20; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 41.19; coffee saturation before 0.727; coffee saturation after 0.515; coffee warmth shift -30.31; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.429; chelsea change rmse 12.97; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 22.57; chelsea saturation before 0.432; chelsea saturation after 0.315; chelsea warmth shift -16.98; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.281; rocket change rmse 21.92; rocket mean luma before 56.39; rocket mean luma after 76.44; rocket contrast before 32.30; rocket contrast after 23.51; rocket saturation before 0.623; rocket saturation after 0.409; rocket warmth shift 7.54; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.175; speed mp per s 0.673; memory java mb 45.34; memory java change mb -6.54; memory native mb 314; memory native change mb -0.001; screen frames 94; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Look Flat, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-27_results.png (1109 x 160 px, 292 KB)

#### PRE-CHK-28: Cinematic night: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:01
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic night: works, with 5 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 5; memory java mb 45.44; memory java change mb 0.033; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera has no Tungsten white balance, so it is automatic
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-28: Cinematic night: colour on the sample photos

- **Status:** Pass, 1648 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:01
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic night: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 253 ms; render astronaut 397 ms; render coffee 256 ms; render chelsea 190 ms; render rocket 254 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 77.99; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.54; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.79; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.11; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.51; astronaut clip high before pct 0.861; astronaut clip high after pct 0.003; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.09; coffee mean luma before 98.31; coffee mean luma after 84.17; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.21; coffee clip high before pct 0.270; coffee clip high after pct 0.036; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.960; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.46; rocket contrast before 32.30; rocket contrast after 31.94; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.49; rocket clip high before pct 0.298; rocket clip high after pct 0.310; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.681; memory java mb 37.05; memory java change mb -8.46; memory native mb 314; memory native change mb -0.025; screen frames 94; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Night tungsten, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-28_results.png (1109 x 160 px, 324 KB)

#### PRE-CHK-29: Smooth 60: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:03
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Smooth 60: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 37.18; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 60 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-29: Smooth 60: colour on the sample photos

- **Status:** Pass, 368 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:03
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Smooth 60: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 44.84; memory java change mb 7.63; memory native mb 314; memory native change mb 0.016; screen frames 16; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-29_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-30: Slow-mo 240: settings work on this phone

- **Status:** Pass, 5 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:03
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Slow-mo 240: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3; memory java mb 44.97; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 240 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-30: Slow-mo 240: colour on the sample photos

- **Status:** Pass, 372 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:03
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Slow-mo 240: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 39.53; memory java change mb -5.48; memory native mb 314; memory native change mb -0.005; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-30_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-31: Slow-mo 120: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:04
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Slow-mo 120: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3; memory java mb 39.63; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 120 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-31: Slow-mo 120: colour on the sample photos

- **Status:** Pass, 360 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:04
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Slow-mo 120: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 52.45; memory java change mb 12.79; memory native mb 314; memory native change mb 0.003; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-31_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-32: Beauty portrait: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:04
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Beauty portrait: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 52.58; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-32: Beauty portrait: colour on the sample photos

- **Status:** Pass, 1636 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:04
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Beauty portrait: 5 of 5 pictures fine (chart: change 21.6, brightness 125 to 139, contrast 74 to 71, saturation 0.18 to 0.22)
- **Timings:** render chart 245 ms; render astronaut 374 ms; render coffee 251 ms; render chelsea 208 ms; render rocket 254 ms
- **Measured:** chart change rmse 21.59; chart mean luma before 125; chart mean luma after 139; chart contrast before 73.52; chart contrast after 70.90; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift 17.50; chart clip high before pct 0.063; chart clip high after pct 0.353; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 66.70; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.648; astronaut change rmse 21.28; astronaut mean luma before 113; astronaut mean luma after 132; astronaut contrast before 75.37; astronaut contrast after 75.24; astronaut saturation before 0.357; astronaut saturation after 0.333; astronaut warmth shift 11.25; astronaut clip high before pct 0.861; astronaut clip high after pct 4.46; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.361; coffee change rmse 27.11; coffee mean luma before 98.31; coffee mean luma after 124; coffee contrast before 58.28; coffee contrast after 56.65; coffee saturation before 0.727; coffee saturation after 0.642; coffee warmth shift 10.44; coffee clip high before pct 0.270; coffee clip high after pct 4.42; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.41; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.29; rocket mean luma before 56.39; rocket mean luma after 70.73; rocket contrast before 32.30; rocket contrast after 34.14; rocket saturation before 0.623; rocket saturation after 0.507; rocket warmth shift 6.67; rocket clip high before pct 0.298; rocket clip high after pct 0.646; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.136; speed mp per s 0.687; memory java mb 45.01; memory java change mb -7.57; memory native mb 314; memory native change mb -0.024; screen frames 92; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.1% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Soft glow, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-32_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-33: Vivid everyday: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:06
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vivid everyday: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.14; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-33: Vivid everyday: colour on the sample photos

- **Status:** Pass, 1629 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:06
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vivid everyday: 5 of 5 pictures fine (chart: change 21.4, brightness 125 to 136, contrast 74 to 77, saturation 0.18 to 0.31)
- **Timings:** render chart 234 ms; render astronaut 396 ms; render coffee 250 ms; render chelsea 201 ms; render rocket 250 ms
- **Measured:** chart change rmse 21.44; chart mean luma before 125; chart mean luma after 136; chart contrast before 73.52; chart contrast after 77.32; chart saturation before 0.183; chart saturation after 0.310; chart warmth shift -6.67; chart clip high before pct 0.063; chart clip high after pct 5.37; chart clip low before pct 0.095; chart clip low after pct 0.088; chart highlight detail kept pct 63.90; chart shadow detail kept pct 110; chart ramp step before 1.00; chart ramp step after 1.50; chart skin hue drift deg 0.020; astronaut change rmse 18.34; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.84; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 5.63; astronaut clip high before pct 0.861; astronaut clip high after pct 3.86; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 0.900; coffee change rmse 16.92; coffee mean luma before 98.31; coffee mean luma after 110; coffee contrast before 58.28; coffee contrast after 63.39; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift 22.93; coffee clip high before pct 0.270; coffee clip high after pct 1.76; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.604; chelsea change rmse 20.82; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 36.85; chelsea saturation before 0.432; chelsea saturation after 0.449; chelsea warmth shift 13.49; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.803; rocket change rmse 18.28; rocket mean luma before 56.39; rocket mean luma after 55.48; rocket contrast before 32.30; rocket contrast after 36.98; rocket saturation before 0.623; rocket saturation after 0.837; rocket warmth shift -26.68; rocket clip high before pct 0.298; rocket clip high after pct 0.530; rocket clip low before pct 0.090; rocket clip low after pct 0.079; rocket skin hue drift deg 1.04; speed mp per s 0.681; memory java mb 49.46; memory java change mb 4.29; memory native mb 314; memory native change mb -0.024; screen frames 93; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 3.0% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Vivid pop, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-33_results.png (1109 x 160 px, 334 KB)

#### PRE-CHK-34: True tone: settings work on this phone

- **Status:** Pass, 6 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:07
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** True tone: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 49.60; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-34: True tone: colour on the sample photos

- **Status:** Pass, 1601 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:07
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** True tone: 5 of 5 pictures fine (chart: change 20.2, brightness 125 to 121, contrast 74 to 82, saturation 0.18 to 0.33)
- **Timings:** render chart 208 ms; render astronaut 385 ms; render coffee 250 ms; render chelsea 204 ms; render rocket 255 ms
- **Measured:** chart change rmse 20.16; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 82.35; chart saturation before 0.183; chart saturation after 0.327; chart warmth shift 23.93; chart clip high before pct 0.063; chart clip high after pct 2.06; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 74.35; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.67; chart skin hue drift deg 0.576; astronaut change rmse 15.60; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 83.84; astronaut saturation before 0.357; astronaut saturation after 0.438; astronaut warmth shift 14.29; astronaut clip high before pct 0.861; astronaut clip high after pct 1.72; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.21; coffee change rmse 14.52; coffee mean luma before 98.31; coffee mean luma after 95.01; coffee contrast before 58.28; coffee contrast after 65.63; coffee saturation before 0.727; coffee saturation after 0.816; coffee warmth shift 10.88; coffee clip high before pct 0.270; coffee clip high after pct 1.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.472; chelsea change rmse 13.08; chelsea mean luma before 117; chelsea mean luma after 114; chelsea contrast before 32.14; chelsea contrast after 42.46; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 12.78; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.955; rocket change rmse 26.25; rocket mean luma before 56.39; rocket mean luma after 35.46; rocket contrast before 32.30; rocket contrast after 34.87; rocket saturation before 0.623; rocket saturation after 0.806; rocket warmth shift 9.34; rocket clip high before pct 0.298; rocket clip high after pct 0.573; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.095; speed mp per s 0.682; memory java mb 43.45; memory java change mb -6.14; memory native mb 314; memory native change mb -0.003; screen frames 91; screen dropped frames 0; screen longest frame ms 16.68
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look True tone, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-34_results.png (1109 x 160 px, 329 KB)

#### PRE-CHK-35: Mono street: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:09
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Mono street: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 43.58; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-35: Mono street: colour on the sample photos

- **Status:** Pass, 2876 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:09
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Mono street: 5 of 5 pictures fine (chart: change 35.4, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 410 ms; render astronaut 775 ms; render coffee 518 ms; render chelsea 403 ms; render rocket 531 ms
- **Measured:** chart change rmse 35.42; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 83.91; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 1.18; chart clip low before pct 0.095; chart clip low after pct 1.33; chart highlight detail kept pct 60.43; chart shadow detail kept pct 50.35; chart ramp step before 1.00; chart ramp step after 3.41; astronaut change rmse 36.23; astronaut mean luma before 113; astronaut mean luma after 118; astronaut contrast before 75.37; astronaut contrast after 85.56; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.659; astronaut clip low before pct 12.36; astronaut clip low after pct 12.35; coffee change rmse 51.56; coffee mean luma before 98.31; coffee mean luma after 100; coffee contrast before 58.28; coffee contrast after 67.14; coffee saturation before 0.727; coffee saturation after 0.000; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.022; coffee clip low before pct 0; coffee clip low after pct 0.003; chelsea change rmse 29.35; chelsea mean luma before 117; chelsea mean luma after 113; chelsea contrast before 32.14; chelsea contrast after 42.69; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.004; rocket change rmse 44.62; rocket mean luma before 56.39; rocket mean luma after 26.76; rocket contrast before 32.30; rocket contrast after 35.73; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.023; rocket clip low before pct 0.090; rocket clip low after pct 0.486; speed mp per s 0.335; memory java mb 47.67; memory java change mb 4.09; memory native mb 314; memory native change mb -0.009; screen frames 168; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (50% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-35_results.png (1109 x 160 px, 207 KB)

#### PRE-CHK-36: Film 400: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:12
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Film 400: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 47.81; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-36: Film 400: colour on the sample photos

- **Status:** Pass, 2846 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:12
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Film 400: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 373 ms; render astronaut 765 ms; render coffee 494 ms; render chelsea 388 ms; render rocket 517 ms
- **Measured:** chart change rmse 18.87; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.05; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.91; chart clip high before pct 0.063; chart clip high after pct 0.007; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 85.85; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 14.00; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.78; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 13.85; astronaut clip high before pct 0.861; astronaut clip high after pct 0.320; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.52; coffee change rmse 13.39; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.35; coffee saturation before 0.727; coffee saturation after 0.683; coffee warmth shift 7.32; coffee clip high before pct 0.270; coffee clip high after pct 0.327; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.509; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.63; rocket mean luma before 56.39; rocket mean luma after 66.46; rocket contrast before 32.30; rocket contrast after 30.55; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.70; rocket clip high before pct 0.298; rocket clip high after pct 0.295; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.345; memory java mb 45.07; memory java change mb -2.74; memory native mb 314; memory native change mb -0.023; screen frames 165; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Look Warm film, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-36_results.png (1109 x 160 px, 345 KB)

#### PRE-CHK-37: Vivid: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:15
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vivid: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.20; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-37: Vivid: colour on the sample photos

- **Status:** Pass, 1607 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vivid: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 245 ms; render astronaut 383 ms; render coffee 253 ms; render chelsea 190 ms; render rocket 252 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.693; memory java mb 53.12; memory java change mb 7.89; memory native mb 314; memory native change mb 0.019; screen frames 91; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-37_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-38: Muted fade: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:16
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Muted fade: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 53.25; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-38: Muted fade: colour on the sample photos

- **Status:** Pass, 2885 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:16
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Muted fade: 5 of 5 pictures fine (chart: change 23.2, brightness 125 to 129, contrast 74 to 56, saturation 0.18 to 0.22)
- **Timings:** render chart 430 ms; render astronaut 747 ms; render coffee 500 ms; render chelsea 379 ms; render rocket 506 ms
- **Measured:** chart change rmse 23.25; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 55.70; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift -0.410; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 70.00; chart shadow detail kept pct 61.86; chart ramp step before 1.00; chart ramp step after 1.60; chart skin hue drift deg 1.16; astronaut change rmse 22.66; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 55.72; astronaut saturation before 0.357; astronaut saturation after 0.315; astronaut warmth shift -7.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.50; coffee change rmse 20.68; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 43.26; coffee saturation before 0.727; coffee saturation after 0.553; coffee warmth shift -19.02; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.028; chelsea change rmse 9.39; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 24.99; chelsea saturation before 0.432; chelsea saturation after 0.364; chelsea warmth shift -8.82; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.29; rocket change rmse 19.99; rocket mean luma before 56.39; rocket mean luma after 75.53; rocket contrast before 32.30; rocket contrast after 23.40; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift -1.79; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.77; speed mp per s 0.350; memory java mb 40.42; memory java change mb -12.84; memory native mb 314; memory native change mb -0.010; screen frames 165; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Look Matte fade, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-38_results.png (1109 x 160 px, 318 KB)

#### PRE-CHK-39: Selfie B&W: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:19
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie B&W: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 40.55; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-39: Selfie B&W: colour on the sample photos

- **Status:** Pass, 2894 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:19
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie B&W: 5 of 5 pictures fine (chart: change 35.8, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 420 ms; render astronaut 775 ms; render coffee 513 ms; render chelsea 428 ms; render rocket 515 ms
- **Measured:** chart change rmse 35.84; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.48; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.357; chart clip low before pct 0.095; chart clip low after pct 0.365; chart highlight detail kept pct 55.13; chart shadow detail kept pct 48.29; chart ramp step before 1.00; chart ramp step after 2.59; astronaut change rmse 38.07; astronaut mean luma before 113; astronaut mean luma after 124; astronaut contrast before 75.37; astronaut contrast after 86.47; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.768; astronaut clip low before pct 12.36; astronaut clip low after pct 12.58; coffee change rmse 53.47; coffee mean luma before 98.31; coffee mean luma after 112; coffee contrast before 58.28; coffee contrast after 67.77; coffee saturation before 0.727; coffee saturation after 0.000; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 29.57; chelsea mean luma before 117; chelsea mean luma after 119; chelsea contrast before 32.14; chelsea contrast after 42.92; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 47.20; rocket mean luma before 56.39; rocket mean luma after 24.86; rocket contrast before 32.30; rocket contrast after 37.23; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.022; rocket clip low before pct 0.090; rocket clip low after pct 0.466; speed mp per s 0.335; memory java mb 48.83; memory java change mb 8.28; memory native mb 314; memory native change mb -0.043; screen frames 169; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Highlights are compressed (55% of their detail kept)
- **Remark:** Shadows are compressed (48% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-39_results.png (1109 x 160 px, 198 KB)

#### PRE-CHK-40: Cinematic B&W: settings work on this phone

- **Status:** Pass, 5 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:22
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic B&W: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 48.96; memory java change mb 0.066; memory native mb 314; memory native change mb 0.008; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-40: Cinematic B&W: colour on the sample photos

- **Status:** Pass, 2898 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:22
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic B&W: 5 of 5 pictures fine (chart: change 37.3, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 430 ms; render astronaut 782 ms; render coffee 519 ms; render chelsea 405 ms; render rocket 521 ms
- **Measured:** chart change rmse 37.27; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.15; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 1.06; chart clip low before pct 0.095; chart clip low after pct 1.36; chart highlight detail kept pct 65.77; chart shadow detail kept pct 50.90; chart ramp step before 1.00; chart ramp step after 3.07; astronaut change rmse 37.24; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.21; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.667; astronaut clip low before pct 12.36; astronaut clip low after pct 12.96; coffee change rmse 53.53; coffee mean luma before 98.31; coffee mean luma after 85.28; coffee contrast before 58.28; coffee contrast after 66.52; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.073; coffee clip low before pct 0; coffee clip low after pct 0.017; chelsea change rmse 31.02; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.35; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.004; rocket change rmse 41.17; rocket mean luma before 56.39; rocket mean luma after 29.55; rocket contrast before 32.30; rocket contrast after 33.94; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.021; rocket clip low before pct 0.090; rocket clip low after pct 0.249; speed mp per s 0.335; memory java mb 40.67; memory java change mb -8.32; memory native mb 314; memory native change mb -0.024; screen frames 171; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-40_results.png (1109 x 160 px, 203 KB)

#### PRE-CHK-41: Cinematic film: settings work on this phone

- **Status:** Pass, 5 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:25
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic film: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 40.80; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-41: Cinematic film: colour on the sample photos

- **Status:** Pass, 2839 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:25
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic film: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 121, contrast 74 to 79, saturation 0.18 to 0.35)
- **Timings:** render chart 387 ms; render astronaut 760 ms; render coffee 493 ms; render chelsea 388 ms; render rocket 503 ms
- **Measured:** chart change rmse 21.53; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 78.90; chart saturation before 0.183; chart saturation after 0.348; chart warmth shift -6.25; chart clip high before pct 0.063; chart clip high after pct 0.347; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 78.00; chart shadow detail kept pct 57.99; chart ramp step before 1.00; chart ramp step after 2.43; chart skin hue drift deg 0.603; astronaut change rmse 14.32; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 80.87; astronaut saturation before 0.357; astronaut saturation after 0.422; astronaut warmth shift 10.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0.835; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.00; coffee change rmse 12.19; coffee mean luma before 98.31; coffee mean luma after 97.98; coffee contrast before 58.28; coffee contrast after 63.56; coffee saturation before 0.727; coffee saturation after 0.768; coffee warmth shift 4.66; coffee clip high before pct 0.270; coffee clip high after pct 1.54; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.93; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.04; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.01; rocket change rmse 30.91; rocket mean luma before 56.39; rocket mean luma after 36.06; rocket contrast before 32.30; rocket contrast after 34.28; rocket saturation before 0.623; rocket saturation after 0.867; rocket warmth shift 8.74; rocket clip high before pct 0.298; rocket clip high after pct 0.454; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.21; speed mp per s 0.348; memory java mb 49.51; memory java change mb 8.68; memory native mb 314; memory native change mb 0.017; screen frames 164; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Remark:** Look Teal & orange, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-41_results.png (1109 x 160 px, 341 KB)

#### PRE-CHK-42: HDR 60: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:28
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** HDR 60: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4; memory java mb 49.64; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 60 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera can't record HDR (HLG) video, so it records standard video
- **Remark:** This phone adjusts: Super steady stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-42: HDR 60: colour on the sample photos

- **Status:** Pass, 383 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:28
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** HDR 60: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 32.81; memory java change mb -16.87; memory native mb 314; memory native change mb -0.023; screen frames 19; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-42_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-43: Vlog walk: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:28
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vlog walk: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3; memory java mb 32.94; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 0.6x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Super steady stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-43: Vlog walk: colour on the sample photos

- **Status:** Pass, 1619 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:28
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vlog walk: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 235 ms; render astronaut 377 ms; render coffee 250 ms; render chelsea 195 ms; render rocket 249 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.697; memory java mb 41.52; memory java change mb 8.55; memory native mb 314; memory native change mb 0.016; screen frames 91; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-43_results.png (1109 x 160 px, 331 KB)

#### PRE-CHK-44: Moon: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:30
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Moon: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 41.65; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 10x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-44: Moon: colour on the sample photos

- **Status:** Pass, 365 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:30
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Moon: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 52.08; memory java change mb 10.39; memory native mb 314; memory native change mb -0.004; screen frames 15; screen dropped frames 4; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-44_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-45: Sport 5x: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:30
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Sport 5x: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2; memory java mb 52.21; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 5x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-45: Sport 5x: colour on the sample photos

- **Status:** Pass, 363 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:30
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Sport 5x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 50.24; memory java change mb -2.00; memory native mb 314; memory native change mb 0.000; screen frames 16; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-45_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-46: Street zone focus: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:31
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Street zone focus: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 50.37; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-46: Street zone focus: colour on the sample photos

- **Status:** Pass, 1588 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:31
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Street zone focus: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 236 ms; render astronaut 384 ms; render coffee 248 ms; render chelsea 189 ms; render rocket 251 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.696; memory java mb 54.74; memory java change mb 4.33; memory native mb 314; memory native change mb -0.009; screen frames 91; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-46_results.png (1109 x 160 px, 326 KB)

#### PRE-CHK-47: Backlit portrait: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:32
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Backlit portrait: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1; memory java mb 54.87; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-47: Backlit portrait: colour on the sample photos

- **Status:** Pass, 347 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:32
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Backlit portrait: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 45.10; memory java change mb -9.80; memory native mb 314; memory native change mb -0.025; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-47_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-48: Snow & beach: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:33
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Snow & beach: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 45.23; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-48: Snow & beach: colour on the sample photos

- **Status:** Pass, 333 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Snow & beach: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 49.57; memory java change mb 4.31; memory native mb 314; memory native change mb -0.004; screen frames 15; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-48_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-49: Smart photo: settings work on this phone

- **Status:** Pass, 4 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:33
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Smart photo: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 49.71; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-49: Smart photo: colour on the sample photos

- **Status:** Pass, 376 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Smart photo: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 43.56; memory java change mb -6.18; memory native mb 314; memory native change mb -0.062; screen frames 18; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-49_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-50: Night stack: settings work on this phone

- **Status:** Pass, 2 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:33
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night stack: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 43.69; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-50: Night stack: colour on the sample photos

- **Status:** Pass, 348 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night stack: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 43.70; memory java change mb -0.029; memory native mb 314; memory native change mb -0.001; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-50_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-51: HDR merge: settings work on this phone

- **Status:** Pass, 5 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:34
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** HDR merge: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 43.83; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-51: HDR merge: colour on the sample photos

- **Status:** Pass, 352 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** HDR merge: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 3 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 249; memory java mb 37.23; memory java change mb -6.63; memory native mb 314; memory native change mb -0.024; screen frames 16; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-51_results.png (1109 x 160 px, 304 KB)

#### PRE-CHK-52: Original: settings work on this phone

- **Status:** Pass, 3 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:34
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Original; id builtin.original; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Original: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0; memory java mb 37.36; memory java change mb 0.066; memory native mb 314; memory native change mb 0.006; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### PRE-RND-52: Original: colour on the sample photos

- **Status:** Pass, 372 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Original; id builtin.original; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Original: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 45.03; memory java change mb 7.63; memory native mb 314; memory native change mb 0.017; screen frames 16; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-52_results.png (1109 x 160 px, 304 KB)

#### PRE-ORIG: Original is first and plain

- **Status:** Pass, 16 ms
- **Area:** Presets
- **Started:** 2026-12-28 16:08:34
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Read the first preset on the ring 2. Check it has no look, filter, retouch or merge
- **Expected:** Original comes first, with the phone's own colours
- **Actual:** Original is first and plain: no look, filter, retouch or merge
- **Measured:** memory java mb 45.16; memory java change mb 0.066; memory native mb 314; memory native change mb 0.055; screen frames 1; screen dropped frames 0; screen longest frame ms 0

### Looks

#### LOOK-01: Look Natural

- **Status:** Pass, 377 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Natural; about The phone's own tone and colour, nothing added
- **Steps:** 1. Apply Natural the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Natural changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Natural: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747; memory java mb 39.74; memory java change mb -5.45; memory native mb 314; memory native change mb -0.047; screen frames 15; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** This look is meant to leave the colours as they are
- **Pictures:** images/LOOK-01_results.png (1109 x 160 px, 304 KB)

#### LOOK-02: Look Rich contrast

- **Status:** Pass, 1599 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Rich contrast; about Deep contrast, dense rich colour, blues and greens with weight; skin stays natural
- **Steps:** 1. Apply Rich contrast the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Rich contrast changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Rich contrast: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 223 ms; render astronaut 380 ms; render coffee 249 ms; render chelsea 194 ms; render rocket 258 ms
- **Measured:** chart change rmse 19.88; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.17; chart clip high before pct 0.063; chart clip high after pct 0.085; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 65.30; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.13; astronaut change rmse 16.59; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.23; astronaut saturation before 0.357; astronaut saturation after 0.424; astronaut warmth shift 5.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.18; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.844; coffee change rmse 19.51; coffee mean luma before 98.31; coffee mean luma after 85.29; coffee contrast before 58.28; coffee contrast after 66.48; coffee saturation before 0.727; coffee saturation after 0.827; coffee warmth shift 4.56; coffee clip high before pct 0.270; coffee clip high after pct 0.703; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.839; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.18; rocket mean luma before 56.39; rocket mean luma after 29.56; rocket contrast before 32.30; rocket contrast after 33.93; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.39; rocket clip high before pct 0.298; rocket clip high after pct 0.486; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.57; speed mp per s 0.691; memory java mb 44.37; memory java change mb 4.56; memory native mb 314; memory native change mb 0.006; screen frames 90; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Pictures:** images/LOOK-02_results.png (1109 x 160 px, 326 KB)

#### LOOK-03: Look Bright & airy

- **Status:** Pass, 1632 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Bright & airy; about Light and airy: lifted midtones, soft cool-clean colour, quiet greens
- **Steps:** 1. Apply Bright & airy the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Bright & airy changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Bright & airy: 5 of 5 pictures fine (chart: change 30.9, brightness 125 to 150, contrast 74 to 75, saturation 0.18 to 0.19)
- **Timings:** render chart 228 ms; render astronaut 382 ms; render coffee 263 ms; render chelsea 192 ms; render rocket 250 ms
- **Measured:** chart change rmse 30.88; chart mean luma before 125; chart mean luma after 150; chart contrast before 73.52; chart contrast after 74.96; chart saturation before 0.183; chart saturation after 0.187; chart warmth shift -4.80; chart clip high before pct 0.063; chart clip high after pct 1.20; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.40; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 2.13; astronaut change rmse 25.46; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 79.68; astronaut saturation before 0.357; astronaut saturation after 0.309; astronaut warmth shift 3.15; astronaut clip high before pct 0.861; astronaut clip high after pct 5.79; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.45; coffee change rmse 30.21; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 61.29; coffee saturation before 0.727; coffee saturation after 0.633; coffee warmth shift 10.01; coffee clip high before pct 0.270; coffee clip high after pct 5.09; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.82; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.11; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.52; rocket mean luma before 56.39; rocket mean luma after 86.43; rocket contrast before 32.30; rocket contrast after 36.44; rocket saturation before 0.623; rocket saturation after 0.560; rocket warmth shift -14.04; rocket clip high before pct 0.298; rocket clip high after pct 0.696; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.749; speed mp per s 0.687; memory java mb 45.18; memory java change mb 0.745; memory native mb 314; memory native change mb -0.018; screen frames 91; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Highlights are compressed (49% of their detail kept)
- **Remark:** 4.9% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.8% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-03_results.png (1109 x 160 px, 331 KB)

#### LOOK-04: Look Warm film

- **Status:** Pass, 2812 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Warm film; about Warm portrait film: creamy highlights, soft faded blacks, olive greens, fine grain
- **Steps:** 1. Apply Warm film the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Warm film changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Warm film: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 368 ms; render astronaut 751 ms; render coffee 505 ms; render chelsea 377 ms; render rocket 492 ms
- **Measured:** chart change rmse 18.87; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.05; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.91; chart clip high before pct 0.063; chart clip high after pct 0.007; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 85.85; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 14.00; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.78; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 13.85; astronaut clip high before pct 0.861; astronaut clip high after pct 0.320; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.52; coffee change rmse 13.39; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.35; coffee saturation before 0.727; coffee saturation after 0.683; coffee warmth shift 7.32; coffee clip high before pct 0.270; coffee clip high after pct 0.327; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.509; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.63; rocket mean luma before 56.39; rocket mean luma after 66.46; rocket contrast before 32.30; rocket contrast after 30.55; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.70; rocket clip high before pct 0.298; rocket clip high after pct 0.295; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.351; memory java mb 36.73; memory java change mb -8.52; memory native mb 314; memory native change mb 0.018; screen frames 161; screen dropped frames 2; screen longest frame ms 33.33
- **Pictures:** images/LOOK-04_results.png (1109 x 160 px, 345 KB)

#### LOOK-05: Look Cool

- **Status:** Pass, 1659 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:41
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Cool; about Crisp and cool: blue-steel shadows, clean whites, calm warm tones
- **Steps:** 1. Apply Cool the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Cool changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Cool: 5 of 5 pictures fine (chart: change 19.9, brightness 125 to 121, contrast 74 to 80, saturation 0.18 to 0.38)
- **Timings:** render chart 279 ms; render astronaut 386 ms; render coffee 251 ms; render chelsea 191 ms; render rocket 267 ms
- **Measured:** chart change rmse 19.85; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 79.88; chart saturation before 0.183; chart saturation after 0.376; chart warmth shift -33.44; chart clip high before pct 0.063; chart clip high after pct 0.248; chart clip low before pct 0.095; chart clip low after pct 0.114; chart highlight detail kept pct 75.13; chart shadow detail kept pct 58.84; chart ramp step before 1.00; chart ramp step after 1.71; chart skin hue drift deg 1.27; astronaut change rmse 14.36; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 82.06; astronaut saturation before 0.357; astronaut saturation after 0.360; astronaut warmth shift -19.40; astronaut clip high before pct 0.861; astronaut clip high after pct 0.738; astronaut clip low before pct 12.36; astronaut clip low after pct 13.00; astronaut skin hue drift deg 1.73; coffee change rmse 14.73; coffee mean luma before 98.31; coffee mean luma after 92.86; coffee contrast before 58.28; coffee contrast after 65.44; coffee saturation before 0.727; coffee saturation after 0.697; coffee warmth shift -21.61; coffee clip high before pct 0.270; coffee clip high after pct 0.446; coffee clip low before pct 0; coffee clip low after pct 0.002; coffee skin hue drift deg 2.10; chelsea change rmse 11.63; chelsea mean luma before 117; chelsea mean luma after 113; chelsea contrast before 32.14; chelsea contrast after 40.73; chelsea saturation before 0.432; chelsea saturation after 0.402; chelsea warmth shift -12.47; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.78; rocket change rmse 23.24; rocket mean luma before 56.39; rocket mean luma after 38.08; rocket contrast before 32.30; rocket contrast after 34.26; rocket saturation before 0.623; rocket saturation after 0.864; rocket warmth shift -8.01; rocket clip high before pct 0.298; rocket clip high after pct 0.056; rocket clip low before pct 0.090; rocket clip low after pct 0.152; rocket skin hue drift deg 3.15; speed mp per s 0.682; memory java mb 49.64; memory java change mb 12.89; memory native mb 314; memory native change mb 0.008; screen frames 95; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (59% of their detail kept)
- **Pictures:** images/LOOK-05_results.png (1109 x 160 px, 331 KB)

#### LOOK-06: Look Matte fade

- **Status:** Pass, 2813 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:43
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Matte fade; about Faded matte film: milky blacks, soft whites, muted earthy colour
- **Steps:** 1. Apply Matte fade the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Matte fade changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Matte fade: 5 of 5 pictures fine (chart: change 23.2, brightness 125 to 129, contrast 74 to 56, saturation 0.18 to 0.22)
- **Timings:** render chart 379 ms; render astronaut 741 ms; render coffee 495 ms; render chelsea 389 ms; render rocket 488 ms
- **Measured:** chart change rmse 23.25; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 55.70; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift -0.410; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 70.00; chart shadow detail kept pct 61.86; chart ramp step before 1.00; chart ramp step after 1.60; chart skin hue drift deg 1.16; astronaut change rmse 22.66; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 55.72; astronaut saturation before 0.357; astronaut saturation after 0.315; astronaut warmth shift -7.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.50; coffee change rmse 20.68; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 43.26; coffee saturation before 0.727; coffee saturation after 0.553; coffee warmth shift -19.02; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.028; chelsea change rmse 9.39; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 24.99; chelsea saturation before 0.432; chelsea saturation after 0.364; chelsea warmth shift -8.82; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.29; rocket change rmse 19.99; rocket mean luma before 56.39; rocket mean luma after 75.53; rocket contrast before 32.30; rocket contrast after 23.40; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift -1.79; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.77; speed mp per s 0.353; memory java mb 40.75; memory java change mb -8.96; memory native mb 314; memory native change mb -0.015; screen frames 160; screen dropped frames 3; screen longest frame ms 50.00
- **Pictures:** images/LOOK-06_results.png (1109 x 160 px, 318 KB)

#### LOOK-07: Look Teal & orange

- **Status:** Pass, 1571 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Teal & orange; about Cinematic teal shadows and amber highlights, skin kept natural
- **Steps:** 1. Apply Teal & orange the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Teal & orange changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Teal & orange: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 121, contrast 74 to 79, saturation 0.18 to 0.35)
- **Timings:** render chart 233 ms; render astronaut 368 ms; render coffee 248 ms; render chelsea 194 ms; render rocket 250 ms
- **Measured:** chart change rmse 21.52; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 78.88; chart saturation before 0.183; chart saturation after 0.348; chart warmth shift -6.27; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 77.72; chart shadow detail kept pct 57.70; chart ramp step before 1.00; chart ramp step after 1.65; chart skin hue drift deg 0.633; astronaut change rmse 14.29; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 80.87; astronaut saturation before 0.357; astronaut saturation after 0.420; astronaut warmth shift 10.52; astronaut clip high before pct 0.861; astronaut clip high after pct 0.567; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.00; coffee change rmse 12.16; coffee mean luma before 98.31; coffee mean luma after 97.98; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.768; coffee warmth shift 4.72; coffee clip high before pct 0.270; coffee clip high after pct 1.06; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.82; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.01; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.02; rocket change rmse 30.95; rocket mean luma before 56.39; rocket mean luma after 36.03; rocket contrast before 32.30; rocket contrast after 34.29; rocket saturation before 0.623; rocket saturation after 0.872; rocket warmth shift 8.55; rocket clip high before pct 0.298; rocket clip high after pct 0.469; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.19; speed mp per s 0.704; memory java mb 49.59; memory java change mb 8.77; memory native mb 314; memory native change mb 0.023; screen frames 88; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Pictures:** images/LOOK-07_results.png (1109 x 160 px, 323 KB)

#### LOOK-08: Look Night tungsten

- **Status:** Pass, 1567 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:47
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Night tungsten; about Night city: deep blue shadows, glowing warm lights, rich neon
- **Steps:** 1. Apply Night tungsten the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Night tungsten changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Night tungsten: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 205 ms; render astronaut 383 ms; render coffee 246 ms; render chelsea 189 ms; render rocket 250 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 77.99; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.54; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.79; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.11; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.51; astronaut clip high before pct 0.861; astronaut clip high after pct 0.003; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.09; coffee mean luma before 98.31; coffee mean luma after 84.17; coffee contrast before 58.28; coffee contrast after 63.55; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.21; coffee clip high before pct 0.270; coffee clip high after pct 0.036; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.960; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.46; rocket contrast before 32.30; rocket contrast after 31.94; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.49; rocket clip high before pct 0.298; rocket clip high after pct 0.310; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.699; memory java mb 39.25; memory java change mb -10.40; memory native mb 314; memory native change mb -0.007; screen frames 89; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Pictures:** images/LOOK-08_results.png (1109 x 160 px, 324 KB)

#### LOOK-09: Look Golden hour

- **Status:** Pass, 1609 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:48
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Golden hour; about Golden hour: warm low sun, amber highlights, warm greens, no orange skin
- **Steps:** 1. Apply Golden hour the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Golden hour changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Golden hour: 5 of 5 pictures fine (chart: change 24.0, brightness 125 to 134, contrast 74 to 74, saturation 0.18 to 0.36)
- **Timings:** render chart 226 ms; render astronaut 374 ms; render coffee 249 ms; render chelsea 210 ms; render rocket 248 ms
- **Measured:** chart change rmse 24.01; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 74.48; chart saturation before 0.183; chart saturation after 0.362; chart warmth shift 39.17; chart clip high before pct 0.063; chart clip high after pct 5.48; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 86.95; chart shadow detail kept pct 98.76; chart ramp step before 1.00; chart ramp step after 1.51; chart skin hue drift deg 0.924; astronaut change rmse 17.27; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 79.09; astronaut saturation before 0.357; astronaut saturation after 0.431; astronaut warmth shift 23.81; astronaut clip high before pct 0.861; astronaut clip high after pct 3.94; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.09; coffee change rmse 18.71; coffee mean luma before 98.31; coffee mean luma after 114; coffee contrast before 58.28; coffee contrast after 61.31; coffee saturation before 0.727; coffee saturation after 0.753; coffee warmth shift 24.58; coffee clip high before pct 0.270; coffee clip high after pct 3.86; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.145; chelsea change rmse 20.89; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 35.31; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 16.47; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.33; rocket change rmse 12.30; rocket mean luma before 56.39; rocket mean luma after 63.51; rocket contrast before 32.30; rocket contrast after 34.58; rocket saturation before 0.623; rocket saturation after 0.429; rocket warmth shift 22.64; rocket clip high before pct 0.298; rocket clip high after pct 0.663; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.336; speed mp per s 0.691; memory java mb 43.46; memory java change mb 4.14; memory native mb 314; memory native change mb 0.002; screen frames 91; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 3.1% more of the picture reaches full brightness in one colour channel
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-09_results.png (1109 x 160 px, 328 KB)

#### LOOK-10: Look Flat

- **Status:** Pass, 1612 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:50
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Flat; about Flat base: low contrast and colour for grading later (Lumora's own curve, not a camera Log profile)
- **Steps:** 1. Apply Flat the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Flat changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Flat: 5 of 5 pictures fine (chart: change 22.2, brightness 125 to 125, contrast 74 to 53, saturation 0.18 to 0.14)
- **Timings:** render chart 236 ms; render astronaut 379 ms; render coffee 244 ms; render chelsea 189 ms; render rocket 254 ms
- **Measured:** chart change rmse 22.22; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 52.90; chart saturation before 0.183; chart saturation after 0.136; chart warmth shift -3.32; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.63; chart shadow detail kept pct 80.21; chart ramp step before 1.00; chart ramp step after 0.966; chart skin hue drift deg 0.239; astronaut change rmse 23.68; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 53.84; astronaut saturation before 0.357; astronaut saturation after 0.240; astronaut warmth shift -12.73; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.104; coffee change rmse 24.20; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 41.19; coffee saturation before 0.727; coffee saturation after 0.515; coffee warmth shift -30.31; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.429; chelsea change rmse 12.97; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 22.57; chelsea saturation before 0.432; chelsea saturation after 0.315; chelsea warmth shift -16.98; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.281; rocket change rmse 21.92; rocket mean luma before 56.39; rocket mean luma after 76.44; rocket contrast before 32.30; rocket contrast after 23.51; rocket saturation before 0.623; rocket saturation after 0.409; rocket warmth shift 7.54; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.175; speed mp per s 0.700; memory java mb 45.25; memory java change mb 1.75; memory native mb 314; memory native change mb -0.016; screen frames 92; screen dropped frames 0; screen longest frame ms 16.67
- **Pictures:** images/LOOK-10_results.png (1109 x 160 px, 292 KB)

#### LOOK-11: Look Fresh food

- **Status:** Pass, 1589 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:52
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Fresh food; about Appetising: warm, juicy reds, oranges and greens, clean contrast
- **Steps:** 1. Apply Fresh food the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Fresh food changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Fresh food: 5 of 5 pictures fine (chart: change 20.1, brightness 125 to 134, contrast 74 to 79, saturation 0.18 to 0.30)
- **Timings:** render chart 228 ms; render astronaut 371 ms; render coffee 252 ms; render chelsea 205 ms; render rocket 245 ms
- **Measured:** chart change rmse 20.15; chart mean luma before 125; chart mean luma after 134; chart contrast before 73.52; chart contrast after 79.28; chart saturation before 0.183; chart saturation after 0.303; chart warmth shift 21.74; chart clip high before pct 0.063; chart clip high after pct 5.96; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 66.48; chart shadow detail kept pct 87.03; chart ramp step before 1.00; chart ramp step after 1.70; chart skin hue drift deg 1.15; astronaut change rmse 17.25; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.94; astronaut saturation before 0.357; astronaut saturation after 0.407; astronaut warmth shift 15.20; astronaut clip high before pct 0.861; astronaut clip high after pct 6.84; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 1.05; coffee change rmse 20.15; coffee mean luma before 98.31; coffee mean luma after 115; coffee contrast before 58.28; coffee contrast after 64.39; coffee saturation before 0.727; coffee saturation after 0.762; coffee warmth shift 23.67; coffee clip high before pct 0.270; coffee clip high after pct 7.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.567; chelsea change rmse 23.95; chelsea mean luma before 117; chelsea mean luma after 140; chelsea contrast before 32.14; chelsea contrast after 37.77; chelsea saturation before 0.432; chelsea saturation after 0.453; chelsea warmth shift 16.13; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.30; rocket change rmse 8.55; rocket mean luma before 56.39; rocket mean luma after 56.68; rocket contrast before 32.30; rocket contrast after 38.04; rocket saturation before 0.623; rocket saturation after 0.680; rocket warmth shift -3.12; rocket clip high before pct 0.298; rocket clip high after pct 0.836; rocket clip low before pct 0.090; rocket clip low after pct 0.074; rocket skin hue drift deg 0.169; speed mp per s 0.696; memory java mb 47.01; memory java change mb 1.70; memory native mb 314; memory native change mb 0.022; screen frames 89; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** 6.0% more of the picture reaches full brightness in one colour channel
- **Remark:** 7.4% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-11_results.png (1109 x 160 px, 334 KB)

#### LOOK-12: Look Soft pastel

- **Status:** Pass, 1600 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:53
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Soft pastel; about Soft pastel: airy lifted tones, minty greens, gentle pink highlights
- **Steps:** 1. Apply Soft pastel the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Soft pastel changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Soft pastel: 5 of 5 pictures fine (chart: change 31.0, brightness 125 to 146, contrast 74 to 68, saturation 0.18 to 0.18)
- **Timings:** render chart 221 ms; render astronaut 376 ms; render coffee 246 ms; render chelsea 191 ms; render rocket 260 ms
- **Measured:** chart change rmse 31.00; chart mean luma before 125; chart mean luma after 146; chart contrast before 73.52; chart contrast after 67.60; chart saturation before 0.183; chart saturation after 0.176; chart warmth shift -1.76; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 49.72; chart shadow detail kept pct 79.44; chart ramp step before 1.00; chart ramp step after 1.77; chart skin hue drift deg 2.07; astronaut change rmse 26.00; astronaut mean luma before 113; astronaut mean luma after 136; astronaut contrast before 75.37; astronaut contrast after 70.77; astronaut saturation before 0.357; astronaut saturation after 0.283; astronaut warmth shift -3.32; astronaut clip high before pct 0.861; astronaut clip high after pct 0.014; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.18; coffee change rmse 32.04; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 55.18; coffee saturation before 0.727; coffee saturation after 0.519; coffee warmth shift -14.88; coffee clip high before pct 0.270; coffee clip high after pct 0.242; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 2.23; chelsea change rmse 29.72; chelsea mean luma before 117; chelsea mean luma after 146; chelsea contrast before 32.14; chelsea contrast after 31.05; chelsea saturation before 0.432; chelsea saturation after 0.328; chelsea warmth shift -4.48; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.02; rocket change rmse 33.11; rocket mean luma before 56.39; rocket mean luma after 89.48; rocket contrast before 32.30; rocket contrast after 31.38; rocket saturation before 0.623; rocket saturation after 0.447; rocket warmth shift -2.39; rocket clip high before pct 0.298; rocket clip high after pct 0.406; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 4.45; speed mp per s 0.696; memory java mb 40.60; memory java change mb -6.48; memory native mb 314; memory native change mb 0.004; screen frames 90; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Highlights are compressed (50% of their detail kept)
- **Pictures:** images/LOOK-12_results.png (1109 x 160 px, 321 KB)

#### LOOK-13: Look Tungsten cinema

- **Status:** Pass, 2804 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Tungsten cinema; about Cinema tungsten: cool blue balance, warm highlights, lifted blacks, grain
- **Steps:** 1. Apply Tungsten cinema the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Tungsten cinema changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Tungsten cinema: 5 of 5 pictures fine (chart: change 20.6, brightness 125 to 120, contrast 74 to 70, saturation 0.18 to 0.45)
- **Timings:** render chart 363 ms; render astronaut 765 ms; render coffee 499 ms; render chelsea 382 ms; render rocket 487 ms
- **Measured:** chart change rmse 20.64; chart mean luma before 125; chart mean luma after 120; chart contrast before 73.52; chart contrast after 70.00; chart saturation before 0.183; chart saturation after 0.448; chart warmth shift -28.74; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.87; chart shadow detail kept pct 59.05; chart ramp step before 1.00; chart ramp step after 2.70; chart skin hue drift deg 0.913; astronaut change rmse 13.06; astronaut mean luma before 113; astronaut mean luma after 112; astronaut contrast before 75.37; astronaut contrast after 70.72; astronaut saturation before 0.357; astronaut saturation after 0.411; astronaut warmth shift -10.21; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.18; coffee change rmse 12.38; coffee mean luma before 98.31; coffee mean luma after 92.88; coffee contrast before 58.28; coffee contrast after 57.00; coffee saturation before 0.727; coffee saturation after 0.670; coffee warmth shift -11.91; coffee clip high before pct 0.270; coffee clip high after pct 0.020; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 2.20; chelsea change rmse 8.32; chelsea mean luma before 117; chelsea mean luma after 112; chelsea contrast before 32.14; chelsea contrast after 34.41; chelsea saturation before 0.432; chelsea saturation after 0.400; chelsea warmth shift -9.27; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.48; rocket change rmse 20.35; rocket mean luma before 56.39; rocket mean luma after 47.45; rocket contrast before 32.30; rocket contrast after 28.88; rocket saturation before 0.623; rocket saturation after 0.889; rocket warmth shift -20.37; rocket clip high before pct 0.298; rocket clip high after pct 0.221; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.70; speed mp per s 0.350; memory java mb 52.61; memory java change mb 11.95; memory native mb 314; memory native change mb 0.006; screen frames 163; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (59% of their detail kept)
- **Pictures:** images/LOOK-13_results.png (1109 x 160 px, 352 KB)

#### LOOK-14: Look Bleach bypass

- **Status:** Pass, 2888 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:08:58
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Bleach bypass; about Bleach bypass: hard contrast, silvery desaturated colour, grain
- **Steps:** 1. Apply Bleach bypass the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Bleach bypass changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Bleach bypass: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 120, contrast 74 to 81, saturation 0.18 to 0.15)
- **Timings:** render chart 390 ms; render astronaut 753 ms; render coffee 514 ms; render chelsea 416 ms; render rocket 492 ms
- **Measured:** chart change rmse 21.49; chart mean luma before 125; chart mean luma after 120; chart contrast before 73.52; chart contrast after 81.39; chart saturation before 0.183; chart saturation after 0.153; chart warmth shift -5.07; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.631; chart highlight detail kept pct 60.80; chart shadow detail kept pct 48.10; chart ramp step before 1.00; chart ramp step after 2.55; chart skin hue drift deg 1.10; astronaut change rmse 16.85; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 82.15; astronaut saturation before 0.357; astronaut saturation after 0.287; astronaut warmth shift -15.98; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 13.22; astronaut skin hue drift deg 2.55; coffee change rmse 21.31; coffee mean luma before 98.31; coffee mean luma after 94.45; coffee contrast before 58.28; coffee contrast after 64.76; coffee saturation before 0.727; coffee saturation after 0.605; coffee warmth shift -39.59; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0.008; coffee skin hue drift deg 0.356; chelsea change rmse 15.87; chelsea mean luma before 117; chelsea mean luma after 109; chelsea contrast before 32.14; chelsea contrast after 41.43; chelsea saturation before 0.432; chelsea saturation after 0.348; chelsea warmth shift -21.25; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.710; rocket change rmse 26.07; rocket mean luma before 56.39; rocket mean luma after 36.82; rocket contrast before 32.30; rocket contrast after 34.04; rocket saturation before 0.623; rocket saturation after 0.607; rocket warmth shift 18.82; rocket clip high before pct 0.298; rocket clip high after pct 0.019; rocket clip low before pct 0.090; rocket clip low after pct 0.180; rocket skin hue drift deg 0.468; speed mp per s 0.343; memory java mb 50.75; memory java change mb -1.92; memory native mb 314; memory native change mb 0.004; screen frames 167; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Shadows are compressed (48% of their detail kept)
- **Pictures:** images/LOOK-14_results.png (1109 x 160 px, 338 KB)

#### LOOK-15: Look Mono red filter

- **Status:** Warning, 2787 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:09:01
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Mono red filter; about Black and white through a red filter: dark skies, bright skin, grain
- **Steps:** 1. Apply Mono red filter the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Mono red filter changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Mono red filter: 4 of 5 pictures fine (chart: change 37.6, brightness 125 to 125, contrast 74 to 85, saturation 0.18 to 0.00)
- **Timings:** render chart 417 ms; render astronaut 783 ms; render coffee 522 ms; render chelsea 401 ms; render rocket 515 ms
- **Measured:** chart change rmse 37.56; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 84.53; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.994; chart clip low before pct 0.095; chart clip low after pct 0.711; chart highlight detail kept pct 67.57; chart shadow detail kept pct 54.30; chart ramp step before 1.00; chart ramp step after 3.17; astronaut change rmse 52.13; astronaut mean luma before 113; astronaut mean luma after 140; astronaut contrast before 75.37; astronaut contrast after 88.30; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.758; astronaut clip low before pct 12.36; astronaut clip low after pct 12.33; coffee change rmse 77.04; coffee mean luma before 98.31; coffee mean luma after 150; coffee contrast before 58.28; coffee contrast after 70.75; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 41.45; chelsea mean luma before 117; chelsea mean luma after 144; chelsea contrast before 32.14; chelsea contrast after 41.71; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.003; rocket change rmse 41.52; rocket mean luma before 56.39; rocket mean luma after 33.14; rocket contrast before 32.30; rocket contrast after 40.53; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.038; rocket clip low before pct 0.090; rocket clip low after pct 0.333; speed mp per s 0.336; memory java mb 37.06; memory java change mb -13.76; memory native mb 314; memory native change mb -0.016; screen frames 163; screen dropped frames 2; screen longest frame ms 33.33
- **Problem:** coffee: Brightness jumps by 51 levels
- **Remark:** Shadows are compressed (54% of their detail kept)
- **Remark:** Black and white result: skin hue not checked
- **Pictures:** images/LOOK-15_results.png (1109 x 160 px, 202 KB)

#### LOOK-16: Look Toned mono

- **Status:** Pass, 2768 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:09:03
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Toned mono; about Soft black and white with warm sepia-toned shadows and grain
- **Steps:** 1. Apply Toned mono the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Toned mono changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Toned mono: 5 of 5 pictures fine (chart: change 32.3, brightness 125 to 129, contrast 74 to 70, saturation 0.18 to 0.13)
- **Timings:** render chart 383 ms; render astronaut 787 ms; render coffee 511 ms; render chelsea 401 ms; render rocket 512 ms
- **Measured:** chart change rmse 32.26; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 69.75; chart saturation before 0.183; chart saturation after 0.131; chart warmth shift -4.68; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 82.28; chart shadow detail kept pct 73.18; chart ramp step before 1.00; chart ramp step after 2.20; astronaut change rmse 33.01; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 69.70; astronaut saturation before 0.357; astronaut saturation after 0.191; astronaut warmth shift -38.61; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; coffee change rmse 48.86; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 53.25; coffee saturation before 0.727; coffee saturation after 0.127; coffee warmth shift -101; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 26.26; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 31.76; chelsea saturation before 0.432; chelsea saturation after 0.044; chelsea warmth shift -57.58; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 29.16; rocket mean luma before 56.39; rocket mean luma after 61.90; rocket contrast before 32.30; rocket contrast after 29.34; rocket saturation before 0.623; rocket saturation after 0.260; rocket warmth shift 53.95; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; speed mp per s 0.338; memory java mb 44.51; memory java change mb 7.38; memory native mb 314; memory native change mb 0.023; screen frames 159; screen dropped frames 3; screen longest frame ms 33.33
- **Remark:** Black and white result: skin hue not checked
- **Pictures:** images/LOOK-16_results.png (1109 x 160 px, 275 KB)

#### LOOK-17: Look Vivid pop

- **Status:** Pass, 1591 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:09:06
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Vivid pop; about Vivid and bright: open shadows, saturated blues and greens, skin kept natural
- **Steps:** 1. Apply Vivid pop the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Vivid pop changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Vivid pop: 5 of 5 pictures fine (chart: change 21.4, brightness 125 to 136, contrast 74 to 77, saturation 0.18 to 0.31)
- **Timings:** render chart 205 ms; render astronaut 376 ms; render coffee 268 ms; render chelsea 192 ms; render rocket 255 ms
- **Measured:** chart change rmse 21.44; chart mean luma before 125; chart mean luma after 136; chart contrast before 73.52; chart contrast after 77.32; chart saturation before 0.183; chart saturation after 0.310; chart warmth shift -6.67; chart clip high before pct 0.063; chart clip high after pct 5.37; chart clip low before pct 0.095; chart clip low after pct 0.088; chart highlight detail kept pct 63.90; chart shadow detail kept pct 110; chart ramp step before 1.00; chart ramp step after 1.50; chart skin hue drift deg 0.020; astronaut change rmse 18.34; astronaut mean luma before 113; astronaut mean luma after 125; astronaut contrast before 75.37; astronaut contrast after 82.84; astronaut saturation before 0.357; astronaut saturation after 0.384; astronaut warmth shift 5.63; astronaut clip high before pct 0.861; astronaut clip high after pct 3.86; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 0.900; coffee change rmse 16.92; coffee mean luma before 98.31; coffee mean luma after 110; coffee contrast before 58.28; coffee contrast after 63.39; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift 22.93; coffee clip high before pct 0.270; coffee clip high after pct 1.76; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.604; chelsea change rmse 20.82; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 36.85; chelsea saturation before 0.432; chelsea saturation after 0.449; chelsea warmth shift 13.49; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.803; rocket change rmse 18.28; rocket mean luma before 56.39; rocket mean luma after 55.48; rocket contrast before 32.30; rocket contrast after 36.98; rocket saturation before 0.623; rocket saturation after 0.837; rocket warmth shift -26.68; rocket clip high before pct 0.298; rocket clip high after pct 0.530; rocket clip low before pct 0.090; rocket clip low after pct 0.079; rocket skin hue drift deg 1.04; speed mp per s 0.684; memory java mb 52.29; memory java change mb 7.75; memory native mb 314; memory native change mb 0.003; screen frames 91; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 3.0% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-17_results.png (1109 x 160 px, 334 KB)

#### LOOK-18: Look True tone

- **Status:** Pass, 1610 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:09:08
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look True tone; about Warm, rich colour with real contrast, like a classic colour negative
- **Steps:** 1. Apply True tone the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** True tone changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** True tone: 5 of 5 pictures fine (chart: change 20.2, brightness 125 to 121, contrast 74 to 82, saturation 0.18 to 0.33)
- **Timings:** render chart 223 ms; render astronaut 374 ms; render coffee 249 ms; render chelsea 201 ms; render rocket 263 ms
- **Measured:** chart change rmse 20.16; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 82.35; chart saturation before 0.183; chart saturation after 0.327; chart warmth shift 23.93; chart clip high before pct 0.063; chart clip high after pct 2.06; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 74.35; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.67; chart skin hue drift deg 0.576; astronaut change rmse 15.60; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 83.84; astronaut saturation before 0.357; astronaut saturation after 0.438; astronaut warmth shift 14.29; astronaut clip high before pct 0.861; astronaut clip high after pct 1.72; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.21; coffee change rmse 14.52; coffee mean luma before 98.31; coffee mean luma after 95.01; coffee contrast before 58.28; coffee contrast after 65.63; coffee saturation before 0.727; coffee saturation after 0.816; coffee warmth shift 10.88; coffee clip high before pct 0.270; coffee clip high after pct 1.72; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.472; chelsea change rmse 13.08; chelsea mean luma before 117; chelsea mean luma after 114; chelsea contrast before 32.14; chelsea contrast after 42.46; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 12.78; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.955; rocket change rmse 26.25; rocket mean luma before 56.39; rocket mean luma after 35.46; rocket contrast before 32.30; rocket contrast after 34.87; rocket saturation before 0.623; rocket saturation after 0.806; rocket warmth shift 9.34; rocket clip high before pct 0.298; rocket clip high after pct 0.573; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.095; speed mp per s 0.687; memory java mb 49.44; memory java change mb -2.92; memory native mb 314; memory native change mb 0.003; screen frames 92; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Pictures:** images/LOOK-18_results.png (1109 x 160 px, 329 KB)

#### LOOK-19: Look Soft glow

- **Status:** Pass, 1589 ms
- **Area:** Looks
- **Started:** 2026-12-28 16:09:09
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Soft glow; about Flattering for faces: soft low contrast, warm rosy glow, gentle colour
- **Steps:** 1. Apply Soft glow the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Soft glow changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Soft glow: 5 of 5 pictures fine (chart: change 21.6, brightness 125 to 139, contrast 74 to 71, saturation 0.18 to 0.22)
- **Timings:** render chart 223 ms; render astronaut 379 ms; render coffee 255 ms; render chelsea 189 ms; render rocket 246 ms
- **Measured:** chart change rmse 21.59; chart mean luma before 125; chart mean luma after 139; chart contrast before 73.52; chart contrast after 70.90; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift 17.50; chart clip high before pct 0.063; chart clip high after pct 0.353; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 66.70; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.648; astronaut change rmse 21.28; astronaut mean luma before 113; astronaut mean luma after 132; astronaut contrast before 75.37; astronaut contrast after 75.24; astronaut saturation before 0.357; astronaut saturation after 0.333; astronaut warmth shift 11.25; astronaut clip high before pct 0.861; astronaut clip high after pct 4.46; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.361; coffee change rmse 27.11; coffee mean luma before 98.31; coffee mean luma after 124; coffee contrast before 58.28; coffee contrast after 56.65; coffee saturation before 0.727; coffee saturation after 0.642; coffee warmth shift 10.44; coffee clip high before pct 0.270; coffee clip high after pct 4.42; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.41; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.29; rocket mean luma before 56.39; rocket mean luma after 70.73; rocket contrast before 32.30; rocket contrast after 34.14; rocket saturation before 0.623; rocket saturation after 0.507; rocket warmth shift 6.67; rocket clip high before pct 0.298; rocket clip high after pct 0.646; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.136; speed mp per s 0.698; memory java mb 50.39; memory java change mb 0.889; memory native mb 314; memory native change mb 0.005; screen frames 89; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** 3.6% more of the picture reaches full brightness in one colour channel
- **Remark:** 4.1% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-19_results.png (1109 x 160 px, 326 KB)

### Editor sliders

#### DEV-001: Light > Exposure

- **Status:** Pass, 8195 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:11
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Exposure; range -5 to 5 EV; default 0; values tried -5, 2.5, 5
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Exposure to -5, then 2.5, then 5 EV 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter overall; no banding, clipping or skin shift at half strength
- **Actual:** Exposure works: brighter overall, 20.21 at the low end to 220.10 at the high end
- **Timings:** render default 7288 ms; render low 182 ms; render mid 164 ms; render high 142 ms
- **Measured:** measure low 20.21; measure mid 190; measure high 220; rmse low vs source 119; rmse high vs source 109; mean luma source 125; mean luma mid 190; clip high mid pct 50.01; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.28; skin hue drift mid deg 1.11; gpu vs reference psnr db 95.56; memory java mb 51.10; memory java change mb 0.647; memory native mb 319; memory native change mb 4.84; screen frames 467; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** At the high end 73% of the picture is clipped white
- **Remark:** Tried at -5, 2.50 and 5
- **Pictures:** images/DEV-001_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-002: Light > Contrast

- **Status:** Pass, 998 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:19
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Contrast; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Contrast to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more contrast; no banding, clipping or skin shift at half strength
- **Actual:** Contrast works: more contrast, 40.49 at the low end to 89.45 at the high end
- **Timings:** render default 213 ms; render low 157 ms; render mid 144 ms; render high 155 ms
- **Measured:** measure low 40.49; measure mid 81.38; measure high 89.45; rmse low vs source 33.20; rmse high vs source 19.65; mean luma source 125; mean luma mid 127; clip high mid pct 1.55; clip low mid pct 1.47; ramp step source 1.00; ramp step mid 1.69; skin hue drift mid deg 0.080; gpu vs reference psnr db 103; memory java mb 65.30; memory java change mb 14.16; memory native mb 319; memory native change mb -0.005; screen frames 38; screen dropped frames 3; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-002_low_mid_high.png (647 x 160 px, 82 KB)

#### DEV-003: Light > Highlights

- **Status:** Pass, 1089 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:20
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Highlights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights works: brighter in its tones, 167.31 at the low end to 239.44 at the high end
- **Timings:** render default 227 ms; render low 138 ms; render mid 165 ms; render high 142 ms
- **Measured:** measure low 167; measure mid 232; measure high 239; rmse low vs source 27.70; rmse high vs source 14.49; mean luma source 125; mean luma mid 130; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.62; skin hue drift mid deg 0.112; gpu vs reference psnr db 98.57; memory java mb 60.90; memory java change mb -4.44; memory native mb 319; memory native change mb 0.022; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-003_low_mid_high.png (647 x 160 px, 67 KB)

#### DEV-004: Light > Shadows

- **Status:** Pass, 1013 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:21
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Shadows; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows works: brighter in its tones, 22.65 at the low end to 65.97 at the high end
- **Timings:** render default 226 ms; render low 148 ms; render mid 135 ms; render high 146 ms
- **Measured:** measure low 22.65; measure mid 47.62; measure high 65.97; rmse low vs source 7.80; rmse high vs source 20.24; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.002; gpu vs reference psnr db 96.35; memory java mb 46.79; memory java change mb -14.14; memory native mb 319; memory native change mb 0.003; screen frames 40; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-004_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-005: Light > Whites

- **Status:** Pass, 984 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:22
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Whites; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Whites to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Whites works: brighter in its tones, 184.67 at the low end to 246.07 at the high end
- **Timings:** render default 250 ms; render low 145 ms; render mid 131 ms; render high 152 ms
- **Measured:** measure low 185; measure mid 241; measure high 246; rmse low vs source 21.06; rmse high vs source 11.55; mean luma source 125; mean luma mid 129; clip high mid pct 5.05; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.62; skin hue drift mid deg 0.021; gpu vs reference psnr db 95.56; memory java mb 65.30; memory java change mb 18.49; memory native mb 319; memory native change mb -0.015; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-005_low_mid_high.png (647 x 160 px, 53 KB)

#### DEV-006: Light > Blacks

- **Status:** Pass, 963 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:23
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Blacks; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blacks to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Blacks works: brighter in its tones, 15.83 at the low end to 48.07 at the high end
- **Timings:** render default 233 ms; render low 157 ms; render mid 141 ms; render high 138 ms
- **Measured:** measure low 15.83; measure mid 38.54; measure high 48.07; rmse low vs source 7.68; rmse high vs source 10.12; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0; ramp step source 1.00; ramp step mid 1.10; skin hue drift mid deg 0.001; gpu vs reference psnr db 98.57; memory java mb 51.70; memory java change mb -13.64; memory native mb 319; memory native change mb 0.003; screen frames 39; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-006_low_mid_high.png (647 x 160 px, 40 KB)

#### DEV-007: Light > Highlights

- **Status:** Pass, 1028 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:24
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Highlights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights works: brighter in its tones, 199.40 at the low end to 247.04 at the high end
- **Timings:** render default 224 ms; render low 158 ms; render mid 151 ms; render high 140 ms
- **Measured:** measure low 199; measure mid 237; measure high 247; rmse low vs source 15.20; rmse high vs source 14.56; mean luma source 125; mean luma mid 129; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.79; skin hue drift mid deg 0.741; gpu vs reference psnr db 99; memory java mb 58.96; memory java change mb 7.26; memory native mb 319; memory native change mb 0.008; screen frames 39; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-007_low_mid_high.png (647 x 160 px, 41 KB)

#### DEV-008: Light > Lights

- **Status:** Pass, 1033 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:25
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Lights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Lights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Lights works: brighter in its tones, 121.11 at the low end to 181.89 at the high end
- **Timings:** render default 221 ms; render low 163 ms; render mid 144 ms; render high 138 ms
- **Measured:** measure low 121; measure mid 166; measure high 182; rmse low vs source 16.12; rmse high vs source 16.98; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.86; skin hue drift mid deg 0.458; gpu vs reference psnr db 103; memory java mb 51.89; memory java change mb 18.32; memory native mb 319; memory native change mb 0.015; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-008_low_mid_high.png (647 x 160 px, 68 KB)

#### DEV-009: Light > Darks

- **Status:** Pass, 1019 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:26
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Darks; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Darks to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Darks works: brighter in its tones, 72.70 at the low end to 135.61 at the high end
- **Timings:** render default 221 ms; render low 159 ms; render mid 141 ms; render high 145 ms
- **Measured:** measure low 72.70; measure mid 119; measure high 136; rmse low vs source 19.79; rmse high vs source 20.53; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.90; skin hue drift mid deg 0.394; gpu vs reference psnr db 103; memory java mb 51.85; memory java change mb -0.078; memory native mb 319; memory native change mb -0.014; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-009_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-010: Light > Shadows

- **Status:** Pass, 1064 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:27
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Shadows; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows works: brighter in its tones, 4.42 at the low end to 57.08 at the high end
- **Timings:** render default 233 ms; render low 164 ms; render mid 149 ms; render high 171 ms
- **Measured:** measure low 4.42; measure mid 43.44; measure high 57.08; rmse low vs source 16.18; rmse high vs source 16.76; mean luma source 125; mean luma mid 129; clip high mid pct 0.063; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 1.66; skin hue drift mid deg 2.28; gpu vs reference psnr db 103; memory java mb 65.32; memory java change mb 13.44; memory native mb 319; memory native change mb 0.002; screen frames 42; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-010_low_mid_high.png (647 x 160 px, 51 KB)

#### DEV-011: Light > Shadows split

- **Status:** Pass, 1075 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:28
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Shadows split; range 10 to 40; default 25; values tried 10, 32.5, 40; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Shadows split to 10, then 32.5, then 40 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows split changed the chart (change 4.18)
- **Timings:** render default 248 ms; render low 151 ms; render mid 145 ms; render high 183 ms
- **Measured:** measure low 4.18; measure mid 1.64; measure high 3.53; rmse low vs source 4.18; rmse high vs source 3.53; mean luma source 124; mean luma mid 124; clip high mid pct 4.93; clip low mid pct 5.03; ramp step source 2; ramp step mid 2.10; gpu vs reference psnr db 95.56; memory java mb 61.24; memory java change mb -4.11; memory native mb 319; memory native change mb 0.021; screen frames 44; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 10, 32.50 and 40
- **Pictures:** images/DEV-011_low_mid_high.png (647 x 160 px, 87 KB)

#### DEV-012: Light > Midtones split

- **Status:** Pass, 1054 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:29
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Midtones split; range 35 to 65; default 50; values tried 35, 57.5, 65; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Midtones split to 35, then 57.5, then 65 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones split changed the chart (change 8.96)
- **Timings:** render default 251 ms; render low 139 ms; render mid 141 ms; render high 134 ms
- **Measured:** measure low 8.96; measure mid 5.32; measure high 7.72; rmse low vs source 8.96; rmse high vs source 7.72; mean luma source 124; mean luma mid 121; clip high mid pct 4.93; clip low mid pct 5.07; ramp step source 2; ramp step mid 2; gpu vs reference psnr db 92.55; memory java mb 33.58; memory java change mb -27.69; memory native mb 319; memory native change mb -0.009; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 35, 57.50 and 65
- **Pictures:** images/DEV-012_low_mid_high.png (647 x 160 px, 79 KB)

#### DEV-013: Light > Highlights split

- **Status:** Pass, 1032 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:31
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Highlights split; range 60 to 90; default 75; values tried 60, 82.5, 90; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Highlights split to 60, then 82.5, then 90 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights split changed the chart (change 3.77)
- **Timings:** render default 228 ms; render low 158 ms; render mid 137 ms; render high 154 ms
- **Measured:** measure low 2.80; measure mid 1.98; measure high 3.77; rmse low vs source 2.80; rmse high vs source 3.77; mean luma source 124; mean luma mid 123; clip high mid pct 5.03; clip low mid pct 5.07; ramp step source 2; ramp step mid 1.79; gpu vs reference psnr db 94.89; memory java mb 33.59; memory java change mb 0.004; memory native mb 319; memory native change mb 0.004; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at 60, 82.50 and 90
- **Pictures:** images/DEV-013_low_mid_high.png (647 x 160 px, 83 KB)

#### DEV-014: Colour > Temp

- **Status:** Pass, 981 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:32
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Temp; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Temp to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets warmer (more red than blue); no banding, clipping or skin shift at half strength
- **Actual:** Temp works: warmer (more red than blue), -39.77 at the low end to 48.84 at the high end
- **Timings:** render default 230 ms; render low 159 ms; render mid 134 ms; render high 151 ms
- **Measured:** measure low -39.77; measure mid 23.78; measure high 48.84; rmse low vs source 23.85; rmse high vs source 18.96; mean luma source 125; mean luma mid 125; clip high mid pct 5.07; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.20; gpu vs reference psnr db 98.57; memory java mb 51.23; memory java change mb 17.64; memory native mb 319; memory native change mb -0.001; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-014_low_mid_high.png (647 x 160 px, 99 KB)

#### DEV-015: Colour > Tint

- **Status:** Pass, 946 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:33
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Tint; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Tint to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more magenta, less green; no banding, clipping or skin shift at half strength
- **Actual:** Tint works: more magenta, less green, -20.55 at the low end to 7.78 at the high end
- **Timings:** render default 224 ms; render low 136 ms; render mid 149 ms; render high 134 ms
- **Measured:** measure low -20.55; measure mid -1.22; measure high 7.78; rmse low vs source 11.55; rmse high vs source 9.81; mean luma source 125; mean luma mid 125; clip high mid pct 4.98; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.25; gpu vs reference psnr db 97.32; memory java mb 49.50; memory java change mb -1.76; memory native mb 319; memory native change mb 0.004; screen frames 37; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-015_low_mid_high.png (647 x 160 px, 96 KB)

#### DEV-016: Colour > Amount

- **Status:** Pass, 931 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Amount; range 0 to 200%; default 100; values tried 0, 150, 200
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Amount to 0, then 150, then 200% 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on; no banding, clipping or skin shift at half strength
- **Actual:** Amount made no change on the chart, which has nothing for it to work on
- **Timings:** render default 230 ms; render low 141 ms; render mid 153 ms; render high 133 ms
- **Measured:** measure low 0; measure mid 0; measure high 0; rmse low vs source 0; rmse high vs source 0; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 41.75; memory java change mb -7.79; memory native mb 319; memory native change mb 0.003; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Expected only where there is something to fix; the chart has none
- **Remark:** Tried at 0, 150 and 200
- **Pictures:** images/DEV-016_low_mid_high.png (647 x 160 px, 21 KB)

#### DEV-017: Colour > Red primary hue

- **Status:** Pass, 937 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Red primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Red primary hue changed the chart (change 11.05)
- **Timings:** render default 211 ms; render low 146 ms; render mid 152 ms; render high 131 ms
- **Measured:** measure low 10.95; measure mid 7.69; measure high 11.05; rmse low vs source 10.95; rmse high vs source 11.05; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100; memory java mb 50.52; memory java change mb 8.74; memory native mb 319; memory native change mb 0.005; screen frames 37; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-017_low_mid_high.png (647 x 160 px, 56 KB)

#### DEV-018: Colour > Red primary saturation

- **Status:** Pass, 924 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Red primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Red primary saturation changed the chart (change 12.91)
- **Timings:** render default 216 ms; render low 141 ms; render mid 130 ms; render high 142 ms
- **Measured:** measure low 10.19; measure mid 9.35; measure high 12.91; rmse low vs source 10.19; rmse high vs source 12.91; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103; memory java mb 46.82; memory java change mb -3.73; memory native mb 319; memory native change mb 0.020; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-018_low_mid_high.png (647 x 160 px, 57 KB)

#### DEV-019: Colour > Green primary hue

- **Status:** Pass, 931 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Green primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Green primary hue changed the chart (change 10.91)
- **Timings:** render default 207 ms; render low 151 ms; render mid 156 ms; render high 139 ms
- **Measured:** measure low 10.89; measure mid 6.63; measure high 10.91; rmse low vs source 10.89; rmse high vs source 10.91; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 98.57; memory java mb 61.38; memory java change mb 14.52; memory native mb 319; memory native change mb 0.003; screen frames 38; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-019_low_mid_high.png (647 x 160 px, 60 KB)

#### DEV-020: Colour > Green primary saturation

- **Status:** Pass, 955 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Green primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Green primary saturation changed the chart (change 12.53)
- **Timings:** render default 242 ms; render low 140 ms; render mid 142 ms; render high 150 ms
- **Measured:** measure low 9.99; measure mid 8.99; measure high 12.53; rmse low vs source 9.99; rmse high vs source 12.53; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 63.99; memory java change mb 2.62; memory native mb 319; memory native change mb 0.003; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-020_low_mid_high.png (647 x 160 px, 61 KB)

#### DEV-021: Colour > Blue primary hue

- **Status:** Pass, 929 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blue primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blue primary hue changed the chart (change 10.41)
- **Timings:** render default 224 ms; render low 135 ms; render mid 139 ms; render high 131 ms
- **Measured:** measure low 10.41; measure mid 6.38; measure high 10.28; rmse low vs source 10.41; rmse high vs source 10.28; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103; memory java mb 33.60; memory java change mb -30.43; memory native mb 319; memory native change mb -0.010; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-021_low_mid_high.png (647 x 160 px, 60 KB)

#### DEV-022: Colour > Blue primary saturation

- **Status:** Pass, 885 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blue primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blue primary saturation changed the chart (change 13.71)
- **Timings:** render default 190 ms; render low 132 ms; render mid 143 ms; render high 139 ms
- **Measured:** measure low 11.33; measure mid 9.43; measure high 13.71; rmse low vs source 11.33; rmse high vs source 13.71; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103; memory java mb 60.49; memory java change mb 26.90; memory native mb 319; memory native change mb 0.019; screen frames 35; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-022_low_mid_high.png (647 x 160 px, 62 KB)

#### DEV-023: Colour > Vibrance

- **Status:** Pass, 1093 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:40
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Vibrance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vibrance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colours; no banding, clipping or skin shift at half strength
- **Actual:** Vibrance works: stronger colours, 0.03 at the low end to 0.24 at the high end
- **Timings:** render default 230 ms; render low 138 ms; render mid 160 ms; render high 155 ms
- **Measured:** measure low 0.032; measure mid 0.211; measure high 0.236; rmse low vs source 26.53; rmse high vs source 9.69; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 94.31; memory java mb 50.29; memory java change mb -10.20; memory native mb 319; memory native change mb -0.013; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-023_low_mid_high.png (647 x 160 px, 63 KB)

#### DEV-024: Colour > Saturation

- **Status:** Pass, 1071 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:41
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colours; no banding, clipping or skin shift at half strength
- **Actual:** Saturation works: stronger colours, 0.00 at the low end to 0.28 at the high end
- **Timings:** render default 236 ms; render low 148 ms; render mid 147 ms; render high 160 ms
- **Measured:** measure low 0; measure mid 0.234; measure high 0.281; rmse low vs source 30.51; rmse high vs source 17.98; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 92.93; memory java mb 42.39; memory java change mb -7.93; memory native mb 319; memory native change mb 0.025; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-024_low_mid_high.png (647 x 160 px, 58 KB)

#### DEV-025: Colour > Red hue

- **Status:** Pass, 1062 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:42
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Red hue changed the chart (change 51.97)
- **Timings:** render default 208 ms; render low 156 ms; render mid 163 ms; render high 148 ms
- **Measured:** measure low -34.43; measure mid 8.83; measure high 17.55; rmse low vs source 5.87; rmse high vs source 3.13; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 53.95; memory java mb 51.36; memory java change mb 8.94; memory native mb 319; memory native change mb -0.012; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-025_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-026: Colour > Red saturation

- **Status:** Pass, 1048 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:43
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Red saturation works: stronger colour in its band, 0.02 at the low end to 1.00 at the high end
- **Timings:** render default 218 ms; render low 161 ms; render mid 169 ms; render high 160 ms
- **Measured:** measure low 0.017; measure mid 0.940; measure high 0.996; rmse low vs source 8.99; rmse high vs source 4.89; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 49.95; memory java mb 48.04; memory java change mb -3.35; memory native mb 319; memory native change mb 0.004; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-026_low_mid_high.png (647 x 160 px, 34 KB)

#### DEV-027: Colour > Red luminance

- **Status:** Pass, 1017 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:44
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Red luminance works: brighter in its colour band, 50.31 at the low end to 146.40 at the high end
- **Timings:** render default 213 ms; render low 158 ms; render mid 164 ms; render high 147 ms
- **Measured:** measure low 50.31; measure mid 115; measure high 146; rmse low vs source 6.81; rmse high vs source 7.10; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 38.29; memory java mb 48.85; memory java change mb 0.774; memory native mb 319; memory native change mb 0.003; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-027_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-028: Colour > Orange hue

- **Status:** Pass, 1015 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:45
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Orange hue changed the chart (change 25.86)
- **Timings:** render default 227 ms; render low 153 ms; render mid 153 ms; render high 150 ms
- **Measured:** measure low -8.02; measure mid 8.83; measure high 17.84; rmse low vs source 1.96; rmse high vs source 3.82; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 54.94; memory java mb 48.18; memory java change mb -0.700; memory native mb 319; memory native change mb 0.003; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-028_low_mid_high.png (647 x 160 px, 27 KB)

#### DEV-029: Colour > Orange saturation

- **Status:** Pass, 1021 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:46
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Orange saturation works: stronger colour in its band, 0.07 at the low end to 1.00 at the high end
- **Timings:** render default 205 ms; render low 159 ms; render mid 159 ms; render high 148 ms
- **Measured:** measure low 0.067; measure mid 0.939; measure high 0.995; rmse low vs source 9.97; rmse high vs source 6.84; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.02; memory java mb 41.78; memory java change mb -6.44; memory native mb 319; memory native change mb 0.003; screen frames 38; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-029_low_mid_high.png (647 x 160 px, 37 KB)

#### DEV-030: Colour > Orange luminance

- **Status:** Pass, 1026 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:47
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Orange luminance works: brighter in its colour band, 104.66 at the low end to 199.31 at the high end
- **Timings:** render default 212 ms; render low 156 ms; render mid 174 ms; render high 151 ms
- **Measured:** measure low 105; measure mid 169; measure high 199; rmse low vs source 11.03; rmse high vs source 12.83; mean luma source 125; mean luma mid 126; clip high mid pct 1.71; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 46.34; memory java mb 47.47; memory java change mb 5.66; memory native mb 319; memory native change mb 0.003; screen frames 39; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-030_low_mid_high.png (647 x 160 px, 29 KB)

#### DEV-031: Colour > Yellow hue

- **Status:** Pass, 1012 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:48
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Yellow hue changed the chart (change 47.07)
- **Timings:** render default 213 ms; render low 151 ms; render mid 166 ms; render high 148 ms
- **Measured:** measure low -22.38; measure mid 10.87; measure high 24.69; rmse low vs source 5.41; rmse high vs source 4.57; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.56; memory java mb 48.94; memory java change mb 1.44; memory native mb 319; memory native change mb 0.008; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-031_low_mid_high.png (647 x 160 px, 42 KB)

#### DEV-032: Colour > Yellow saturation

- **Status:** Pass, 1051 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:49
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 225 ms; render low 162 ms; render mid 148 ms; render high 169 ms
- **Measured:** measure low 0.002; measure mid 0.960; measure high 0.997; rmse low vs source 11.01; rmse high vs source 6.26; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.78; memory java mb 64.47; memory java change mb 15.53; memory native mb 319; memory native change mb 0.003; screen frames 40; screen dropped frames 4; screen longest frame ms 66.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-032_low_mid_high.png (647 x 160 px, 54 KB)

#### DEV-033: Colour > Yellow luminance

- **Status:** Pass, 1091 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:50
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow luminance works: brighter in its colour band, 140.96 at the low end to 255.00 at the high end
- **Timings:** render default 245 ms; render low 161 ms; render mid 162 ms; render high 185 ms
- **Measured:** measure low 141; measure mid 228; measure high 255; rmse low vs source 7.99; rmse high vs source 15.86; mean luma source 125; mean luma mid 126; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 40.09; memory java mb 48.65; memory java change mb -15.81; memory native mb 319; memory native change mb 0.002; screen frames 43; screen dropped frames 3; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-033_low_mid_high.png (647 x 160 px, 44 KB)

#### DEV-034: Colour > Green hue

- **Status:** Pass, 1045 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:52
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Green hue changed the chart (change 96.49)
- **Timings:** render default 236 ms; render low 153 ms; render mid 165 ms; render high 149 ms
- **Measured:** measure low -46.87; measure mid 37.51; measure high 49.62; rmse low vs source 9.18; rmse high vs source 12.74; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 42.98; memory java mb 48.97; memory java change mb 0.287; memory native mb 319; memory native change mb 0.003; screen frames 41; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-034_low_mid_high.png (647 x 160 px, 42 KB)

#### DEV-035: Colour > Green saturation

- **Status:** Pass, 1129 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:53
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Green saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 224 ms; render low 203 ms; render mid 176 ms; render high 184 ms
- **Measured:** measure low 0.000; measure mid 0.960; measure high 0.998; rmse low vs source 15.58; rmse high vs source 11.17; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 44.91; memory java mb 50.32; memory java change mb 1.31; memory native mb 319; memory native change mb 0.003; screen frames 48; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-035_low_mid_high.png (647 x 160 px, 53 KB)

#### DEV-036: Colour > Green luminance

- **Status:** Pass, 1064 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:54
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Green luminance works: brighter in its colour band, 115.60 at the low end to 240.25 at the high end
- **Timings:** render default 236 ms; render low 156 ms; render mid 158 ms; render high 160 ms
- **Measured:** measure low 116; measure mid 199; measure high 240; rmse low vs source 11.89; rmse high vs source 19.61; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 39.07; memory java mb 53.43; memory java change mb 3.08; memory native mb 319; memory native change mb 0.019; screen frames 42; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-036_low_mid_high.png (647 x 160 px, 44 KB)

#### DEV-037: Colour > Aqua hue

- **Status:** Pass, 1086 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:55
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Aqua hue changed the chart (change 47.61)
- **Timings:** render default 230 ms; render low 189 ms; render mid 165 ms; render high 155 ms
- **Measured:** measure low -25.36; measure mid 10.95; measure high 22.24; rmse low vs source 4.49; rmse high vs source 4.56; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.05; memory java mb 47.48; memory java change mb -5.96; memory native mb 319; memory native change mb -0.010; screen frames 45; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-037_low_mid_high.png (647 x 160 px, 24 KB)

#### DEV-038: Colour > Aqua saturation

- **Status:** Pass, 1048 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:56
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 221 ms; render low 161 ms; render mid 178 ms; render high 152 ms
- **Measured:** measure low 0; measure mid 0.960; measure high 0.998; rmse low vs source 9.43; rmse high vs source 4.27; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.43; memory java mb 51.74; memory java change mb 4.23; memory native mb 319; memory native change mb 0.003; screen frames 41; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-038_low_mid_high.png (647 x 160 px, 34 KB)

#### DEV-039: Colour > Aqua luminance

- **Status:** Pass, 1093 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:57
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua luminance works: brighter in its colour band, 124.79 at the low end to 252.01 at the high end
- **Timings:** render default 252 ms; render low 174 ms; render mid 155 ms; render high 176 ms
- **Measured:** measure low 125; measure mid 211; measure high 252; rmse low vs source 6.42; rmse high vs source 13.96; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 41.01; memory java mb 65.38; memory java change mb 13.61; memory native mb 319; memory native change mb 0.002; screen frames 45; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-039_low_mid_high.png (647 x 160 px, 24 KB)

#### DEV-040: Colour > Blue hue

- **Status:** Pass, 1077 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:58
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Blue hue changed the chart (change 54.37)
- **Timings:** render default 220 ms; render low 152 ms; render mid 174 ms; render high 171 ms
- **Measured:** measure low -31.91; measure mid 10.89; measure high 22.46; rmse low vs source 6.21; rmse high vs source 3.09; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 54.07; memory java mb 50.36; memory java change mb -15.05; memory native mb 319; memory native change mb 0.003; screen frames 43; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-040_low_mid_high.png (647 x 160 px, 23 KB)

#### DEV-041: Colour > Blue saturation

- **Status:** Pass, 1132 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:09:59
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Blue saturation works: stronger colour in its band, 0.03 at the low end to 0.84 at the high end
- **Timings:** render default 236 ms; render low 215 ms; render mid 180 ms; render high 155 ms
- **Measured:** measure low 0.028; measure mid 0.818; measure high 0.839; rmse low vs source 8.05; rmse high vs source 3.74; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 52.41; memory java mb 57.99; memory java change mb 7.59; memory native mb 319; memory native change mb 0.020; screen frames 47; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-041_low_mid_high.png (647 x 160 px, 35 KB)

#### DEV-042: Colour > Blue luminance

- **Status:** Pass, 1085 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:00
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Blue luminance works: brighter in its colour band, 63.95 at the low end to 138.84 at the high end
- **Timings:** render default 213 ms; render low 183 ms; render mid 181 ms; render high 170 ms
- **Measured:** measure low 63.95; measure mid 116; measure high 139; rmse low vs source 4.09; rmse high vs source 5.19; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 49.45; memory java mb 51.19; memory java change mb -6.83; memory native mb 319; memory native change mb -0.014; screen frames 45; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-042_low_mid_high.png (647 x 160 px, 26 KB)

#### DEV-043: Colour > Purple hue

- **Status:** Pass, 1182 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:01
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Purple hue changed the chart (change 32.99)
- **Timings:** render default 220 ms; render low 166 ms; render mid 157 ms; render high 234 ms
- **Measured:** measure low -14.74; measure mid 8.73; measure high 18.25; rmse low vs source 2.30; rmse high vs source 2.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 55.39; memory java mb 65.39; memory java change mb 14.16; memory native mb 319; memory native change mb 0.003; screen frames 46; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-043_low_mid_high.png (647 x 160 px, 24 KB)

#### DEV-044: Colour > Purple saturation

- **Status:** Pass, 1088 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:03
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Purple saturation works: stronger colour in its band, 0.22 at the low end to 0.99 at the high end
- **Timings:** render default 260 ms; render low 162 ms; render mid 162 ms; render high 160 ms
- **Measured:** measure low 0.221; measure mid 0.902; measure high 0.987; rmse low vs source 6.64; rmse high vs source 4.55; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.62; memory java mb 50.80; memory java change mb -14.62; memory native mb 319; memory native change mb 0.011; screen frames 44; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-044_low_mid_high.png (647 x 160 px, 33 KB)

#### DEV-045: Colour > Purple luminance

- **Status:** Pass, 1078 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:04
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Purple luminance works: brighter in its colour band, 55.97 at the low end to 123.19 at the high end
- **Timings:** render default 238 ms; render low 156 ms; render mid 164 ms; render high 159 ms
- **Measured:** measure low 55.97; measure mid 104; measure high 123; rmse low vs source 3.88; rmse high vs source 4.39; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.90; memory java mb 40.65; memory java change mb -10.18; memory native mb 319; memory native change mb 0.024; screen frames 42; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-045_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-046: Colour > Magenta hue

- **Status:** Pass, 1063 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:05
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Magenta hue changed the chart (change 51.12)
- **Timings:** render default 212 ms; render low 174 ms; render mid 159 ms; render high 147 ms
- **Measured:** measure low -22.63; measure mid 14.71; measure high 28.48; rmse low vs source 3.17; rmse high vs source 5.66; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.69; memory java mb 46.87; memory java change mb 6.16; memory native mb 319; memory native change mb 0.003; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-046_low_mid_high.png (647 x 160 px, 25 KB)

#### DEV-047: Colour > Magenta saturation

- **Status:** Pass, 1033 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:06
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta saturation works: stronger colour in its band, 0.14 at the low end to 0.99 at the high end
- **Timings:** render default 211 ms; render low 157 ms; render mid 161 ms; render high 169 ms
- **Measured:** measure low 0.136; measure mid 0.926; measure high 0.994; rmse low vs source 7.30; rmse high vs source 4.76; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.20; memory java mb 60.57; memory java change mb 13.66; memory native mb 319; memory native change mb -0.010; screen frames 40; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-047_low_mid_high.png (647 x 160 px, 35 KB)

#### DEV-048: Colour > Magenta luminance

- **Status:** Pass, 1054 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:07
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta luminance works: brighter in its colour band, 60.57 at the low end to 148.30 at the high end
- **Timings:** render default 215 ms; render low 152 ms; render mid 174 ms; render high 170 ms
- **Measured:** measure low 60.57; measure mid 121; measure high 148; rmse low vs source 4.94; rmse high vs source 5.84; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.41; memory java mb 51.43; memory java change mb 17.74; memory native mb 319; memory native change mb -0.002; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-048_low_mid_high.png (647 x 160 px, 27 KB)

#### DEV-049: Colour > Shadows hue

- **Status:** Pass, 1126 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:08
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Shadows hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Shadows saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows saturation 60 so the slider has something to work on 3. Set Shadows hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows hue changed the chart (change 9.44)
- **Timings:** render default 235 ms; render low 167 ms; render mid 155 ms; render high 150 ms
- **Measured:** measure low 4.47; measure mid 8.22; measure high 9.44; rmse low vs source 4.47; rmse high vs source 9.44; mean luma source 124; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.087; ramp step source 1.25; ramp step mid 1.18; gpu vs reference psnr db 96.35; memory java mb 33.66; memory java change mb -17.80; memory native mb 319; memory native change mb 0.007; screen frames 42; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-049_low_mid_high.png (647 x 160 px, 64 KB)

#### DEV-050: Colour > Shadows saturation

- **Status:** Pass, 1078 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:09
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Shadows saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Shadows hue 220
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220 so the slider has something to work on 3. Set Shadows saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows saturation changed the chart (change 10.36)
- **Timings:** render default 234 ms; render low 149 ms; render mid 148 ms; render high 157 ms
- **Measured:** measure low 0; measure mid 4.66; measure high 10.36; rmse low vs source 0; rmse high vs source 10.36; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.26; gpu vs reference psnr db 95.56; memory java mb 49.00; memory java change mb 15.31; memory native mb 319; memory native change mb -0.002; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-050_low_mid_high.png (647 x 160 px, 56 KB)

#### DEV-051: Colour > Shadows luminance

- **Status:** Pass, 1062 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Shadows luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows luminance works: brighter in its tones, 18.98 at the low end to 50.25 at the high end
- **Timings:** render default 227 ms; render low 146 ms; render mid 155 ms; render high 148 ms
- **Measured:** measure low 18.98; measure mid 41.88; measure high 50.25; rmse low vs source 8.90; rmse high vs source 9.59; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.042; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.001; gpu vs reference psnr db 94.89; memory java mb 47.51; memory java change mb -1.52; memory native mb 319; memory native change mb 0.002; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-051_low_mid_high.png (647 x 160 px, 51 KB)

#### DEV-052: Colour > Midtones hue

- **Status:** Pass, 1089 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:11
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Midtones hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Midtones saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones saturation 60 so the slider has something to work on 3. Set Midtones hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones hue changed the chart (change 17.03)
- **Timings:** render default 233 ms; render low 149 ms; render mid 155 ms; render high 160 ms
- **Measured:** measure low 9.10; measure mid 14.57; measure high 17.03; rmse low vs source 9.10; rmse high vs source 17.03; mean luma source 124; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.42; ramp step mid 1.27; gpu vs reference psnr db 93.80; memory java mb 41.82; memory java change mb -5.72; memory native mb 319; memory native change mb 0.003; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-052_low_mid_high.png (647 x 160 px, 71 KB)

#### DEV-053: Colour > Midtones saturation

- **Status:** Pass, 1057 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:12
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Midtones saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Midtones hue 40
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones hue 40 so the slider has something to work on 3. Set Midtones saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones saturation changed the chart (change 21.45)
- **Timings:** render default 225 ms; render low 140 ms; render mid 163 ms; render high 146 ms
- **Measured:** measure low 0; measure mid 7.96; measure high 21.45; rmse low vs source 0; rmse high vs source 21.45; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.36; gpu vs reference psnr db 93.80; memory java mb 33.67; memory java change mb -8.19; memory native mb 319; memory native change mb 0.007; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-053_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-054: Colour > Midtones luminance

- **Status:** Pass, 1082 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:13
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Midtones luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Midtones luminance works: brighter in its tones, 100.59 at the low end to 151.59 at the high end
- **Timings:** render default 227 ms; render low 143 ms; render mid 174 ms; render high 166 ms
- **Measured:** measure low 101; measure mid 139; measure high 152; rmse low vs source 16.65; rmse high vs source 17.09; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.59; skin hue drift mid deg 0.005; gpu vs reference psnr db 93.80; memory java mb 60.79; memory java change mb 27.09; memory native mb 319; memory native change mb 0.015; screen frames 43; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-054_low_mid_high.png (647 x 160 px, 65 KB)

#### DEV-055: Colour > Highlights hue

- **Status:** Pass, 1122 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:14
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Highlights hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Highlights saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights saturation 60 so the slider has something to work on 3. Set Highlights hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights hue changed the chart (change 13.77)
- **Timings:** render default 261 ms; render low 149 ms; render mid 190 ms; render high 152 ms
- **Measured:** measure low 5.92; measure mid 11.82; measure high 13.77; rmse low vs source 5.92; rmse high vs source 13.77; mean luma source 124; mean luma mid 125; clip high mid pct 4.78; clip low mid pct 0.095; ramp step source 1.29; ramp step mid 1.38; gpu vs reference psnr db 94.31; memory java mb 60.69; memory java change mb -0.135; memory native mb 319; memory native change mb 0.002; screen frames 46; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-055_low_mid_high.png (647 x 160 px, 64 KB)

#### DEV-056: Colour > Highlights saturation

- **Status:** Pass, 1155 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:16
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Highlights saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Highlights hue 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights hue 50 so the slider has something to work on 3. Set Highlights saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights saturation changed the chart (change 15.15)
- **Timings:** render default 250 ms; render low 142 ms; render mid 159 ms; render high 157 ms
- **Measured:** measure low 0; measure mid 6.76; measure high 15.15; rmse low vs source 0; rmse high vs source 15.15; mean luma source 125; mean luma mid 125; clip high mid pct 4.92; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.23; gpu vs reference psnr db 95.56; memory java mb 44.38; memory java change mb -16.34; memory native mb 319; memory native change mb 0.003; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-056_low_mid_high.png (647 x 160 px, 52 KB)

#### DEV-057: Colour > Highlights luminance

- **Status:** Pass, 1078 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:17
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Highlights luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights luminance works: brighter in its tones, 205.90 at the low end to 228.63 at the high end
- **Timings:** render default 219 ms; render low 154 ms; render mid 157 ms; render high 166 ms
- **Measured:** measure low 206; measure mid 223; measure high 229; rmse low vs source 7.32; rmse high vs source 7.89; mean luma source 125; mean luma mid 127; clip high mid pct 0.080; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.55; skin hue drift mid deg 0.003; gpu vs reference psnr db 93.34; memory java mb 46.89; memory java change mb 2.48; memory native mb 319; memory native change mb 0.002; screen frames 41; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-057_low_mid_high.png (647 x 160 px, 52 KB)

#### DEV-058: Colour > Global hue

- **Status:** Pass, 1182 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Global hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Global saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global saturation 60 so the slider has something to work on 3. Set Global hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Global hue changed the chart (change 25.54)
- **Timings:** render default 241 ms; render low 188 ms; render mid 161 ms; render high 170 ms
- **Measured:** measure low 12.60; measure mid 21.95; measure high 25.54; rmse low vs source 12.60; rmse high vs source 25.54; mean luma source 123; mean luma mid 125; clip high mid pct 4.78; clip low mid pct 0.087; ramp step source 1.34; ramp step mid 1.24; gpu vs reference psnr db 91.88; memory java mb 51.12; memory java change mb 4.20; memory native mb 319; memory native change mb 0.003; screen frames 46; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-058_low_mid_high.png (647 x 160 px, 97 KB)

#### DEV-059: Colour > Global saturation

- **Status:** Pass, 1154 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:19
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Global saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Global hue 30
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global hue 30 so the slider has something to work on 3. Set Global saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Global saturation changed the chart (change 28.27)
- **Timings:** render default 244 ms; render low 185 ms; render mid 158 ms; render high 178 ms
- **Measured:** measure low 0; measure mid 11.52; measure high 28.27; rmse low vs source 0; rmse high vs source 28.27; mean luma source 125; mean luma mid 123; clip high mid pct 4.94; clip low mid pct 0.107; ramp step source 1.00; ramp step mid 1.27; gpu vs reference psnr db 91.03; memory java mb 64.52; memory java change mb 13.37; memory native mb 319; memory native change mb -0.015; screen frames 43; screen dropped frames 4; screen longest frame ms 50.00
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-059_low_mid_high.png (647 x 160 px, 79 KB)

#### DEV-060: Colour > Global luminance

- **Status:** Pass, 1130 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Global luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter overall; no banding, clipping or skin shift at half strength
- **Actual:** Global luminance works: brighter overall, 104.74 at the low end to 145.46 at the high end
- **Timings:** render default 260 ms; render low 153 ms; render mid 155 ms; render high 173 ms
- **Measured:** measure low 105; measure mid 135; measure high 145; rmse low vs source 21.70; rmse high vs source 22.64; mean luma source 125; mean luma mid 135; clip high mid pct 0.080; clip low mid pct 0.042; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.072; gpu vs reference psnr db 91.88; memory java mb 40.71; memory java change mb -23.85; memory native mb 319; memory native change mb 0.021; screen frames 42; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-060_low_mid_high.png (647 x 160 px, 75 KB)

#### DEV-061: Colour > Blending

- **Status:** Pass, 1138 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:21
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blending; range 0 to 100; default 50; values tried 0, 75, 100; also set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50 so the slider has something to work on 3. Set Blending to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blending changed the chart (change 1.59)
- **Timings:** render default 232 ms; render low 158 ms; render mid 164 ms; render high 176 ms
- **Measured:** measure low 1.59; measure mid 0.780; measure high 1.28; rmse low vs source 1.59; rmse high vs source 1.28; mean luma source 124; mean luma mid 125; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.31; ramp step mid 1.23; gpu vs reference psnr db 94.31; memory java mb 49.00; memory java change mb 8.26; memory native mb 319; memory native change mb -0.014; screen frames 45; screen dropped frames 0; screen longest frame ms 16.68
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-061_low_mid_high.png (647 x 160 px, 86 KB)

#### DEV-062: Colour > Balance

- **Status:** Pass, 1102 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:22
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Balance; range -100 to 100; default 0; values tried -100, 50, 100; also set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50 so the slider has something to work on 3. Set Balance to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Balance changed the chart (change 6.12)
- **Timings:** render default 239 ms; render low 160 ms; render mid 153 ms; render high 150 ms
- **Measured:** measure low 6.12; measure mid 2.47; measure high 5.02; rmse low vs source 6.12; rmse high vs source 5.02; mean luma source 124; mean luma mid 124; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.31; ramp step mid 1.23; gpu vs reference psnr db 93.80; memory java mb 33.68; memory java change mb -15.35; memory native mb 319; memory native change mb 0.007; screen frames 43; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-062_low_mid_high.png (647 x 160 px, 91 KB)

#### DEV-063: Colour > Black & white

- **Status:** Pass, 1027 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:23
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Black & white; range 0 to 1; default 0; values tried 0, 0.5, 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white to 0, then 0.5, then 1 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets colour goes away (black and white); no banding, clipping or skin shift at half strength
- **Actual:** Black & white works: colour goes away (black and white), -0.18 at the low end to -0.00 at the high end
- **Timings:** render default 221 ms; render low 149 ms; render mid 143 ms; render high 153 ms
- **Measured:** measure low -0.183; measure mid 0; measure high 0; rmse low vs source 0; rmse high vs source 31.29; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 51.29; memory java change mb 17.51; memory native mb 319; memory native change mb 0.008; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 0.50 and 1
- **Pictures:** images/DEV-063_low_mid_high.png (647 x 160 px, 36 KB)

#### DEV-064: Colour > Red

- **Status:** Pass, 1038 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:25
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Red to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Red works: brighter in its colour band, 77.20 at the low end to 167.00 at the high end
- **Timings:** render default 243 ms; render low 151 ms; render mid 154 ms; render high 150 ms
- **Measured:** measure low 77.20; measure mid 139; measure high 167; rmse low vs source 4.73; rmse high vs source 6.61; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 47.29; memory java mb 41.85; memory java change mb -9.48; memory native mb 319; memory native change mb 0.003; screen frames 39; screen dropped frames 4; screen longest frame ms 50.01
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-064_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-065: Colour > Orange

- **Status:** Pass, 1031 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:26
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Orange to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Orange works: brighter in its colour band, 108.77 at the low end to 207.79 at the high end
- **Timings:** render default 237 ms; render low 153 ms; render mid 166 ms; render high 158 ms
- **Measured:** measure low 109; measure mid 177; measure high 208; rmse low vs source 6.34; rmse high vs source 8.09; mean luma source 127; mean luma mid 128; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 46.68; memory java mb 49.37; memory java change mb 7.50; memory native mb 319; memory native change mb 0.003; screen frames 44; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-065_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-066: Colour > Yellow

- **Status:** Pass, 1036 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:27
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Yellow to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow works: brighter in its colour band, 136.89 at the low end to 255.00 at the high end
- **Timings:** render default 230 ms; render low 152 ms; render mid 157 ms; render high 169 ms
- **Measured:** measure low 137; measure mid 239; measure high 255; rmse low vs source 8.90; rmse high vs source 8.44; mean luma source 127; mean luma mid 128; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 45.86; memory java mb 49.72; memory java change mb 0.311; memory native mb 319; memory native change mb 0.002; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-066_low_mid_high.png (647 x 160 px, 29 KB)

#### DEV-067: Colour > Green

- **Status:** Pass, 1007 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:28
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Green to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Green works: brighter in its colour band, 124.74 at the low end to 255.00 at the high end
- **Timings:** render default 228 ms; render low 151 ms; render mid 153 ms; render high 149 ms
- **Measured:** measure low 125; measure mid 219; measure high 255; rmse low vs source 11.84; rmse high vs source 14.53; mean luma source 127; mean luma mid 129; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 42.00; memory java mb 61.53; memory java change mb 11.78; memory native mb 319; memory native change mb 0.018; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-067_low_mid_high.png (647 x 160 px, 30 KB)

#### DEV-068: Colour > Aqua

- **Status:** Pass, 1006 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:29
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Aqua to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua works: brighter in its colour band, 136.16 at the low end to 255.00 at the high end
- **Timings:** render default 236 ms; render low 153 ms; render mid 162 ms; render high 152 ms
- **Measured:** measure low 136; measure mid 223; measure high 255; rmse low vs source 6.66; rmse high vs source 8.20; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 45.42; memory java mb 66.33; memory java change mb 4.76; memory native mb 319; memory native change mb -0.016; screen frames 42; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-068_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-069: Colour > Blue

- **Status:** Pass, 1021 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:30
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Blue to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Blue works: brighter in its colour band, 70.01 at the low end to 152.00 at the high end
- **Timings:** render default 216 ms; render low 164 ms; render mid 159 ms; render high 150 ms
- **Measured:** measure low 70.01; measure mid 126; measure high 152; rmse low vs source 4.26; rmse high vs source 5.99; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.16; memory java mb 50.39; memory java change mb -15.97; memory native mb 319; memory native change mb 0.002; screen frames 38; screen dropped frames 5; screen longest frame ms 66.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-069_low_mid_high.png (647 x 160 px, 17 KB)

#### DEV-070: Colour > Purple

- **Status:** Pass, 1012 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:31
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Purple to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Purple works: brighter in its colour band, 74.17 at the low end to 137.96 at the high end
- **Timings:** render default 207 ms; render low 163 ms; render mid 167 ms; render high 154 ms
- **Measured:** measure low 74.17; measure mid 119; measure high 138; rmse low vs source 3.46; rmse high vs source 4.52; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.62; memory java mb 41.59; memory java change mb -8.84; memory native mb 319; memory native change mb 0.025; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-070_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-071: Colour > Magenta

- **Status:** Pass, 1011 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:32
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Magenta to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta works: brighter in its colour band, 86.64 at the low end to 169.00 at the high end
- **Timings:** render default 233 ms; render low 153 ms; render mid 152 ms; render high 147 ms
- **Measured:** measure low 86.64; measure mid 144; measure high 169; rmse low vs source 4.52; rmse high vs source 6.01; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.13; memory java mb 53.39; memory java change mb 11.77; memory native mb 319; memory native change mb 0.000; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-071_low_mid_high.png (647 x 160 px, 18 KB)

#### DEV-072: Effects > Texture

- **Status:** Pass, 1018 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:33
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Texture; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Texture to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Texture works: more fine detail, 82.95 at the low end to 148.73 at the high end
- **Timings:** render default 220 ms; render low 162 ms; render mid 146 ms; render high 151 ms
- **Measured:** measure low 82.95; measure mid 139; measure high 149; rmse low vs source 3.64; rmse high vs source 17.47; mean luma source 125; mean luma mid 124; clip high mid pct 4.82; clip low mid pct 2.69; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.075; gpu vs reference psnr db 98.57; memory java mb 41.63; memory java change mb -11.79; memory native mb 319; memory native change mb 0.000; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-072_low_mid_high.png (647 x 160 px, 75 KB)

#### DEV-073: Effects > Clarity

- **Status:** Pass, 1072 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:34
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Clarity; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Clarity to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Clarity works: more fine detail, 87.36 at the low end to 90.39 at the high end
- **Timings:** render default 227 ms; render low 146 ms; render mid 157 ms; render high 144 ms
- **Measured:** measure low 87.36; measure mid 89.28; measure high 90.39; rmse low vs source 1.91; rmse high vs source 3.91; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.48; skin hue drift mid deg 0.007; gpu vs reference psnr db 97.32; memory java mb 49.73; memory java change mb 8.07; memory native mb 319; memory native change mb -0.011; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-073_low_mid_high.png (647 x 160 px, 74 KB)

#### DEV-074: Effects > Dehaze

- **Status:** Pass, 1135 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:35
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Dehaze; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Dehaze to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more contrast; no banding, clipping or skin shift at half strength
- **Actual:** Dehaze works: more contrast, 40.09 at the low end to 70.68 at the high end
- **Timings:** render default 230 ms; render low 150 ms; render mid 158 ms; render high 165 ms
- **Measured:** measure low 40.09; measure mid 73.11; measure high 70.68; rmse low vs source 65.54; rmse high vs source 23.04; mean luma source 125; mean luma mid 114; clip high mid pct 0; clip low mid pct 0.118; ramp step source 1.00; ramp step mid 5.66; skin hue drift mid deg 1.22; gpu vs reference psnr db 97.32; memory java mb 49.08; memory java change mb -0.680; memory native mb 319; memory native change mb 0.002; screen frames 43; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-074_low_mid_high.png (647 x 160 px, 81 KB)

#### DEV-075: Effects > Vignette

- **Status:** Pass, 1093 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:36
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Vignette; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets lighter corners; no banding, clipping or skin shift at half strength
- **Actual:** Vignette works: lighter corners, 42.32 at the low end to 115.23 at the high end
- **Timings:** render default 218 ms; render low 144 ms; render mid 155 ms; render high 168 ms
- **Measured:** measure low 42.32; measure mid 107; measure high 115; rmse low vs source 45.33; rmse high vs source 18.26; mean luma source 125; mean luma mid 131; clip high mid pct 0.881; clip low mid pct 0.064; ramp step source 1.00; ramp step mid 1.52; skin hue drift mid deg 0.054; gpu vs reference psnr db 99; memory java mb 49.62; memory java change mb 0.508; memory native mb 319; memory native change mb 0.002; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-075_low_mid_high.png (647 x 160 px, 82 KB)

#### DEV-076: Effects > Midpoint

- **Status:** Pass, 1032 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:37
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Midpoint; range 0 to 100; default 50; values tried 0, 75, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Midpoint to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midpoint changed the chart (change 28.83)
- **Timings:** render default 221 ms; render low 133 ms; render mid 151 ms; render high 143 ms
- **Measured:** measure low 28.83; measure mid 17.33; measure high 27.33; rmse low vs source 28.83; rmse high vs source 27.33; mean luma source 104; mean luma mid 117; clip high mid pct 0; clip low mid pct 0.251; ramp step source 1.03; ramp step mid 1.17; gpu vs reference psnr db 97.32; memory java mb 51.35; memory java change mb 1.70; memory native mb 319; memory native change mb 0.002; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-076_low_mid_high.png (647 x 160 px, 69 KB)

#### DEV-077: Effects > Feather

- **Status:** Pass, 1044 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:38
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Feather; range 0 to 100; default 50; values tried 0, 75, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Feather to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Feather changed the chart (change 9.98)
- **Timings:** render default 210 ms; render low 139 ms; render mid 154 ms; render high 153 ms
- **Measured:** measure low 9.98; measure mid 3.25; measure high 5.57; rmse low vs source 9.98; rmse high vs source 5.57; mean luma source 104; mean luma mid 103; clip high mid pct 0; clip low mid pct 0.770; ramp step source 1.03; ramp step mid 1.07; gpu vs reference psnr db 94.89; memory java mb 33.68; memory java change mb -17.70; memory native mb 319; memory native change mb 0.007; screen frames 40; screen dropped frames 0; screen longest frame ms 16.68
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-077_low_mid_high.png (647 x 160 px, 80 KB)

#### DEV-078: Effects > Roundness

- **Status:** Pass, 1027 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:39
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Roundness; range -100 to 100; default 0; values tried -100, 50, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Roundness to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Roundness changed the chart (change 10.84)
- **Timings:** render default 195 ms; render low 163 ms; render mid 144 ms; render high 153 ms
- **Measured:** measure low 10.84; measure mid 2.89; measure high 6.11; rmse low vs source 10.84; rmse high vs source 6.11; mean luma source 104; mean luma mid 104; clip high mid pct 0; clip low mid pct 1.16; ramp step source 1.03; ramp step mid 1.03; gpu vs reference psnr db 98.57; memory java mb 50.92; memory java change mb 17.14; memory native mb 319; memory native change mb 0.006; screen frames 38; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-078_low_mid_high.png (647 x 160 px, 75 KB)

#### DEV-079: Effects > Highlights

- **Status:** Pass, 1038 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Highlights; range 0 to 100; default 0; values tried 0, 50, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Highlights to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights changed the chart (change 18.76)
- **Timings:** render default 222 ms; render low 140 ms; render mid 145 ms; render high 152 ms
- **Measured:** measure low 0; measure mid 8.74; measure high 18.76; rmse low vs source 0; rmse high vs source 18.76; mean luma source 104; mean luma mid 107; clip high mid pct 0; clip low mid pct 1.17; ramp step source 1.03; ramp step mid 1.21; gpu vs reference psnr db 97.32; memory java mb 60.63; memory java change mb 9.68; memory native mb 319; memory native change mb 0.019; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-079_low_mid_high.png (647 x 160 px, 51 KB)

#### DEV-080: Effects > Grain

- **Status:** Pass, 1003 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:41
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Grain; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more grain on the flat grey patch; no banding, clipping or skin shift at half strength
- **Actual:** Grain works: more grain on the flat grey patch, 0.00 at the low end to 8.02 at the high end
- **Timings:** render default 224 ms; render low 138 ms; render mid 158 ms; render high 145 ms
- **Measured:** measure low 0; measure mid 4.03; measure high 8.02; rmse low vs source 0; rmse high vs source 6.55; mean luma source 125; mean luma mid 125; clip high mid pct 0.806; clip low mid pct 0.278; ramp step source 1.00; ramp step mid 3.62; skin hue drift mid deg 0; gpu vs reference psnr db 103; memory java mb 33.72; memory java change mb -26.94; memory native mb 319; memory native change mb -0.011; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-080_low_mid_high.png (647 x 160 px, 113 KB)

#### DEV-081: Effects > Size

- **Status:** Pass, 1063 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:42
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Size; range 0 to 100; default 25; values tried 0, 62.5, 100; also set Grain 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain 60 so the slider has something to work on 3. Set Size to 0, then 62.5, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Size changed the chart (change 5.54)
- **Timings:** render default 246 ms; render low 164 ms; render mid 186 ms; render high 144 ms
- **Measured:** measure low 4.81; measure mid 5.55; measure high 5.54; rmse low vs source 4.81; rmse high vs source 5.54; mean luma source 125; mean luma mid 125; clip high mid pct 1.01; clip low mid pct 0.433; ramp step source 4.14; ramp step mid 4.14; gpu vs reference psnr db 94.89; memory java mb 61.37; memory java change mb 27.55; memory native mb 319; memory native change mb 0.023; screen frames 43; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Tried at 0, 62.50 and 100
- **Pictures:** images/DEV-081_low_mid_high.png (647 x 160 px, 123 KB)

#### DEV-082: Effects > Roughness

- **Status:** Pass, 1021 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:43
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Roughness; range 0 to 100; default 50; values tried 0, 75, 100; also set Grain 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain 60 so the slider has something to work on 3. Set Roughness to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Roughness changed the chart (change 1.56)
- **Timings:** render default 243 ms; render low 138 ms; render mid 152 ms; render high 145 ms
- **Measured:** measure low 1.56; measure mid 0.856; measure high 1.56; rmse low vs source 1.56; rmse high vs source 1.56; mean luma source 125; mean luma mid 125; clip high mid pct 0.911; clip low mid pct 0.411; ramp step source 4.14; ramp step mid 3.97; gpu vs reference psnr db 99; memory java mb 51.68; memory java change mb -9.72; memory native mb 319; memory native change mb -0.015; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-082_low_mid_high.png (647 x 160 px, 128 KB)

#### DEV-083: Detail > Sharpening

- **Status:** Pass, 1020 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:44
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Sharpening; range 0 to 150; default 0; values tried 0, 75, 150
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening to 0, then 75, then 150 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Sharpening works: more fine detail, 88.10 at the low end to 148.75 at the high end
- **Timings:** render default 212 ms; render low 143 ms; render mid 162 ms; render high 161 ms
- **Measured:** measure low 88.10; measure mid 145; measure high 149; rmse low vs source 0; rmse high vs source 16.08; mean luma source 125; mean luma mid 124; clip high mid pct 3.06; clip low mid pct 5.30; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.118; gpu vs reference psnr db 95.56; memory java mb 53.08; memory java change mb 1.37; memory native mb 319; memory native change mb 0.003; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 75 and 150
- **Pictures:** images/DEV-083_low_mid_high.png (647 x 160 px, 71 KB)

#### DEV-084: Detail > Radius

- **Status:** Pass, 1089 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:45
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Radius; range 0.5 to 3; default 1; values tried 0.5, 2, 3; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Radius to 0.5, then 2, then 3 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Radius changed the chart (change 4.31)
- **Timings:** render default 246 ms; render low 159 ms; render mid 181 ms; render high 156 ms
- **Measured:** measure low 4.31; measure mid 2.21; measure high 3.12; rmse low vs source 4.31; rmse high vs source 3.12; mean luma source 124; mean luma mid 124; clip high mid pct 5.13; clip low mid pct 8.89; ramp step source 1.00; ramp step mid 1.07; gpu vs reference psnr db 100; memory java mb 42.78; memory java change mb -10.33; memory native mb 319; memory native change mb 0.002; screen frames 45; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0.50, 2 and 3
- **Pictures:** images/DEV-084_low_mid_high.png (647 x 160 px, 76 KB)

#### DEV-085: Detail > Detail

- **Status:** Pass, 1084 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:46
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 25; values tried 0, 62.5, 100; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Detail to 0, then 62.5, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 0.60)
- **Timings:** render default 255 ms; render low 160 ms; render mid 175 ms; render high 162 ms
- **Measured:** measure low 0.386; measure mid 0.452; measure high 0.604; rmse low vs source 0.386; rmse high vs source 0.604; mean luma source 124; mean luma mid 124; clip high mid pct 3.09; clip low mid pct 8.23; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 60.36; memory java change mb 17.54; memory native mb 319; memory native change mb 0.019; screen frames 46; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 62.50 and 100
- **Pictures:** images/DEV-085_low_mid_high.png (647 x 160 px, 66 KB)

#### DEV-086: Detail > Masking

- **Status:** Pass, 1090 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:47
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Masking; range 0 to 100; default 0; values tried 0, 50, 100; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Masking to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Masking changed the chart (change 8.40)
- **Timings:** render default 235 ms; render low 177 ms; render mid 155 ms; render high 157 ms
- **Measured:** measure low 0; measure mid 8.06; measure high 8.40; rmse low vs source 0; rmse high vs source 8.40; mean luma source 124; mean luma mid 124; clip high mid pct 0.786; clip low mid pct 4.61; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99; memory java mb 47.85; memory java change mb -12.54; memory native mb 319; memory native change mb 0.002; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-086_low_mid_high.png (647 x 160 px, 52 KB)

#### DEV-087: Detail > Noise reduction

- **Status:** Pass, 1135 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:49
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Noise reduction; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Noise reduction to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets less noise in the noisy patch; no banding, clipping or skin shift at half strength
- **Actual:** Noise reduction works: less noise in the noisy patch, -8.15 at the low end to -4.25 at the high end
- **Timings:** render default 232 ms; render low 165 ms; render mid 168 ms; render high 156 ms
- **Measured:** measure low -8.15; measure mid -6.61; measure high -4.25; rmse low vs source 0; rmse high vs source 1.95; mean luma source 125; mean luma mid 125; clip high mid pct 0.061; clip low mid pct 0.093; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0; gpu vs reference psnr db 103; memory java mb 50.97; memory java change mb 3.09; memory native mb 319; memory native change mb 0.003; screen frames 42; screen dropped frames 4; screen longest frame ms 50.00
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-087_low_mid_high.png (647 x 160 px, 60 KB)

#### DEV-088: Detail > Detail

- **Status:** Pass, 1070 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:50
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 50; values tried 0, 75, 100; also set Noise reduction 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Noise reduction 60 so the slider has something to work on 3. Set Detail to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 0.80)
- **Timings:** render default 239 ms; render low 148 ms; render mid 150 ms; render high 162 ms
- **Measured:** measure low 0.550; measure mid 0.444; measure high 0.804; rmse low vs source 0.550; rmse high vs source 0.804; mean luma source 125; mean luma mid 125; clip high mid pct 0.058; clip low mid pct 0.089; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100; memory java mb 53.10; memory java change mb 2.10; memory native mb 319; memory native change mb -0.016; screen frames 41; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-088_low_mid_high.png (647 x 160 px, 57 KB)

#### DEV-089: Detail > Colour noise

- **Status:** Pass, 1114 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:51
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Colour noise; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Colour noise to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets less colour noise in the noisy patch; no banding, clipping or skin shift at half strength
- **Actual:** Colour noise works: less colour noise in the noisy patch, -5.22 at the low end to -1.29 at the high end
- **Timings:** render default 237 ms; render low 152 ms; render mid 161 ms; render high 167 ms
- **Measured:** measure low -5.22; measure mid -2.36; measure high -1.29; rmse low vs source 0; rmse high vs source 1.93; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.056; gpu vs reference psnr db 99; memory java mb 55.40; memory java change mb 2.26; memory native mb 319; memory native change mb 0.003; screen frames 44; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-089_low_mid_high.png (647 x 160 px, 56 KB)

#### DEV-090: Detail > Detail

- **Status:** Pass, 1128 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:52
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 50; values tried 0, 75, 100; also set Colour noise 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Colour noise 60 so the slider has something to work on 3. Set Detail to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 1.07)
- **Timings:** render default 267 ms; render low 154 ms; render mid 156 ms; render high 157 ms
- **Measured:** measure low 0.851; measure mid 0.576; measure high 1.07; rmse low vs source 0.851; rmse high vs source 1.07; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100; memory java mb 55.14; memory java change mb -0.291; memory native mb 319; memory native change mb 0.001; screen frames 44; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-090_low_mid_high.png (647 x 160 px, 48 KB)

#### DEV-MIX-01: Combined edit: Bright and airy

- **Status:** Pass, 2265 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:53
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure 0.6; Highlights -40; Shadows 40; Vibrance 20
- **Steps:** 1. Set Exposure 0.6, Highlights -40, Shadows 40, Vibrance 20 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Bright and airy: 5 of 5 pictures fine (chart: change 20.0, brightness 125 to 143, contrast 74 to 71, saturation 0.18 to 0.19)
- **Timings:** render chart 250 ms; render astronaut 474 ms; render coffee 292 ms; render chelsea 225 ms; render rocket 291 ms
- **Measured:** chart change rmse 20.03; chart mean luma before 125; chart mean luma after 143; chart contrast before 73.52; chart contrast after 70.52; chart saturation before 0.183; chart saturation after 0.189; chart warmth shift 2.50; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.032; chart highlight detail kept pct 34.30; chart shadow detail kept pct 164; chart ramp step before 1.00; chart ramp step after 1.93; chart skin hue drift deg 0.067; astronaut change rmse 19.35; astronaut mean luma before 113; astronaut mean luma after 128; astronaut contrast before 75.37; astronaut contrast after 76.90; astronaut saturation before 0.357; astronaut saturation after 0.354; astronaut warmth shift 7.67; astronaut clip high before pct 0.861; astronaut clip high after pct 0.014; astronaut clip low before pct 12.36; astronaut clip low after pct 11.11; astronaut skin hue drift deg 0.223; coffee change rmse 23.19; coffee mean luma before 98.31; coffee mean luma after 117; coffee contrast before 58.28; coffee contrast after 57.17; coffee saturation before 0.727; coffee saturation after 0.722; coffee warmth shift 24.83; coffee clip high before pct 0.270; coffee clip high after pct 0.023; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.054; chelsea change rmse 19.57; chelsea mean luma before 117; chelsea mean luma after 136; chelsea contrast before 32.14; chelsea contrast after 28.96; chelsea saturation before 0.432; chelsea saturation after 0.445; chelsea warmth shift 14.10; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.052; rocket change rmse 28.59; rocket mean luma before 56.39; rocket mean luma after 79.20; rocket contrast before 32.30; rocket contrast after 33.52; rocket saturation before 0.623; rocket saturation after 0.645; rocket warmth shift -25.01; rocket clip high before pct 0.298; rocket clip high after pct 0.054; rocket clip low before pct 0.090; rocket clip low after pct 0.034; rocket skin hue drift deg 0.023; gpu vs reference psnr db 94.89; memory java mb 46.45; memory java change mb -8.72; memory native mb 319; memory native change mb 0.003; screen frames 95; screen dropped frames 9; screen longest frame ms 66.67
- **Remark:** Highlights are compressed (34% of their detail kept)
- **Remark:** Settings: Exposure 0.60, Highlights -40, Shadows 40, Vibrance 20
- **Pictures:** images/DEV-MIX-01_results.png (1109 x 160 px, 323 KB)

#### DEV-MIX-02: Combined edit: Moody contrast

- **Status:** Pass, 2140 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:55
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure -0.3; Contrast 40; Clarity 25; Vignette -30
- **Steps:** 1. Set Exposure -0.3, Contrast 40, Clarity 25, Vignette -30 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Moody contrast: 5 of 5 pictures fine (chart: change 24.0, brightness 125 to 104, contrast 74 to 69, saturation 0.18 to 0.19)
- **Timings:** render chart 236 ms; render astronaut 401 ms; render coffee 308 ms; render chelsea 202 ms; render rocket 265 ms
- **Measured:** chart change rmse 24.01; chart mean luma before 125; chart mean luma after 104; chart contrast before 73.52; chart contrast after 69.31; chart saturation before 0.183; chart saturation after 0.186; chart warmth shift -1.44; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 4.45; chart highlight detail kept pct 147; chart shadow detail kept pct 38.83; chart ramp step before 1.00; chart ramp step after 1.34; chart skin hue drift deg 0.008; astronaut change rmse 21.78; astronaut mean luma before 113; astronaut mean luma after 95.82; astronaut contrast before 75.37; astronaut contrast after 69.84; astronaut saturation before 0.357; astronaut saturation after 0.364; astronaut warmth shift -7.67; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 14.02; astronaut skin hue drift deg 0.004; coffee change rmse 23.48; coffee mean luma before 98.31; coffee mean luma after 79.25; coffee contrast before 58.28; coffee contrast after 54.75; coffee saturation before 0.727; coffee saturation after 0.745; coffee warmth shift -21.38; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0.105; coffee skin hue drift deg 0.001; chelsea change rmse 24.00; chelsea mean luma before 117; chelsea mean luma after 95.08; chelsea contrast before 32.14; chelsea contrast after 32.39; chelsea saturation before 0.432; chelsea saturation after 0.444; chelsea warmth shift -10.45; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.001; chelsea skin hue drift deg 0.002; rocket change rmse 20.76; rocket mean luma before 56.39; rocket mean luma after 38.52; rocket contrast before 32.30; rocket contrast after 29.82; rocket saturation before 0.623; rocket saturation after 0.658; rocket warmth shift 12.45; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0.432; rocket skin hue drift deg 0.007; gpu vs reference psnr db 93.80; memory java mb 38.08; memory java change mb -8.43; memory native mb 319; memory native change mb -0.002; screen frames 85; screen dropped frames 11; screen longest frame ms 66.67
- **Remark:** Shadows are compressed (39% of their detail kept)
- **Remark:** Settings: Exposure -0.30, Contrast 40, Clarity 25, Vignette -30
- **Pictures:** images/DEV-MIX-02_results.png (1109 x 160 px, 315 KB)

#### DEV-MIX-03: Combined edit: Warm sunset

- **Status:** Pass, 2298 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:10:57
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Temp 35; Tint 8; Saturation 15; Dehaze 15
- **Steps:** 1. Set Temp 35, Tint 8, Saturation 15, Dehaze 15 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Warm sunset: 5 of 5 pictures fine (chart: change 7.7, brightness 125 to 122, contrast 74 to 74, saturation 0.18 to 0.28)
- **Timings:** render chart 261 ms; render astronaut 460 ms; render coffee 301 ms; render chelsea 231 ms; render rocket 290 ms
- **Measured:** chart change rmse 7.67; chart mean luma before 125; chart mean luma after 122; chart contrast before 73.52; chart contrast after 74.12; chart saturation before 0.183; chart saturation after 0.282; chart warmth shift 11.23; chart clip high before pct 0.063; chart clip high after pct 4.97; chart clip low before pct 0.095; chart clip low after pct 0.111; chart highlight detail kept pct 95.10; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 2.77; chart skin hue drift deg 1.11; astronaut change rmse 5.67; astronaut mean luma before 113; astronaut mean luma after 111; astronaut contrast before 75.37; astronaut contrast after 74.84; astronaut saturation before 0.357; astronaut saturation after 0.406; astronaut warmth shift 9.63; astronaut clip high before pct 0.861; astronaut clip high after pct 1.50; astronaut clip low before pct 12.36; astronaut clip low after pct 12.40; astronaut skin hue drift deg 1.34; coffee change rmse 5.16; coffee mean luma before 98.31; coffee mean luma after 96.44; coffee contrast before 58.28; coffee contrast after 57.95; coffee saturation before 0.727; coffee saturation after 0.775; coffee warmth shift 8.51; coffee clip high before pct 0.270; coffee clip high after pct 2.07; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.523; chelsea change rmse 5.28; chelsea mean luma before 117; chelsea mean luma after 115; chelsea contrast before 32.14; chelsea contrast after 32.25; chelsea saturation before 0.432; chelsea saturation after 0.497; chelsea warmth shift 10.40; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.61; rocket change rmse 4.26; rocket mean luma before 56.39; rocket mean luma after 54.71; rocket contrast before 32.30; rocket contrast after 32.28; rocket saturation before 0.623; rocket saturation after 0.667; rocket warmth shift -2.12; rocket clip high before pct 0.298; rocket clip high after pct 0.375; rocket clip low before pct 0.090; rocket clip low after pct 0.101; rocket skin hue drift deg 0.855; gpu vs reference psnr db 92.20; memory java mb 38.09; memory java change mb -0.033; memory native mb 319; memory native change mb 0.002; screen frames 96; screen dropped frames 8; screen longest frame ms 66.67
- **Remark:** Settings: Temp 35, Tint 8, Saturation 15, Dehaze 15
- **Pictures:** images/DEV-MIX-03_results.png (1109 x 160 px, 326 KB)

#### DEV-MIX-04: Combined edit: Film

- **Status:** Pass, 2333 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:11:00
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Contrast -15; Blacks 25; Grain 35; Shadows saturation 30; Shadows hue 200
- **Steps:** 1. Set Contrast -15, Blacks 25, Grain 35, Shadows saturation 30, Shadows hue 200 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Film: 5 of 5 pictures fine (chart: change 7.2, brightness 125 to 125, contrast 74 to 67, saturation 0.18 to 0.25)
- **Timings:** render chart 261 ms; render astronaut 445 ms; render coffee 327 ms; render chelsea 260 ms; render rocket 340 ms
- **Measured:** chart change rmse 7.19; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 67.03; chart saturation before 0.183; chart saturation after 0.253; chart warmth shift -3.05; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 95.73; chart shadow detail kept pct 94.20; chart ramp step before 1.00; chart ramp step after 2.69; chart skin hue drift deg 0.255; astronaut change rmse 6.92; astronaut mean luma before 113; astronaut mean luma after 114; astronaut contrast before 75.37; astronaut contrast after 69.57; astronaut saturation before 0.357; astronaut saturation after 0.375; astronaut warmth shift -1.72; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.693; coffee change rmse 6.99; coffee mean luma before 98.31; coffee mean luma after 101; coffee contrast before 58.28; coffee contrast after 52.51; coffee saturation before 0.727; coffee saturation after 0.693; coffee warmth shift -0.996; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.035; chelsea change rmse 4.05; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 29.28; chelsea saturation before 0.432; chelsea saturation after 0.421; chelsea warmth shift -0.996; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.301; rocket change rmse 9.53; rocket mean luma before 56.39; rocket mean luma after 62.08; rocket contrast before 32.30; rocket contrast after 29.14; rocket saturation before 0.623; rocket saturation after 0.691; rocket warmth shift -14.46; rocket clip high before pct 0.298; rocket clip high after pct 0.001; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 2.12; gpu vs reference psnr db 91.88; memory java mb 53.58; memory java change mb 15.46; memory native mb 319; memory native change mb 0.006; screen frames 101; screen dropped frames 7; screen longest frame ms 50.00
- **Remark:** Settings: Contrast -15, Blacks 25, Grain 35, Shadows saturation 30, Shadows hue 200
- **Pictures:** images/DEV-MIX-04_results.png (1109 x 160 px, 353 KB)

#### DEV-MIX-05: Combined edit: Night clean-up

- **Status:** Pass, 2496 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:11:02
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Shadows 50; Noise reduction 60; Colour noise 60; Sharpening 40
- **Steps:** 1. Set Shadows 50, Noise reduction 60, Colour noise 60, Sharpening 40 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Night clean-up: 5 of 5 pictures fine (chart: change 10.8, brightness 125 to 130, contrast 74 to 73, saturation 0.18 to 0.18)
- **Timings:** render chart 288 ms; render astronaut 482 ms; render coffee 319 ms; render chelsea 256 ms; render rocket 321 ms
- **Measured:** chart change rmse 10.80; chart mean luma before 125; chart mean luma after 130; chart contrast before 73.52; chart contrast after 73.39; chart saturation before 0.183; chart saturation after 0.180; chart warmth shift 0.055; chart clip high before pct 0.063; chart clip high after pct 0.487; chart clip low before pct 0.095; chart clip low after pct 0.109; chart highlight detail kept pct 99.30; chart shadow detail kept pct 143; chart ramp step before 1.00; chart ramp step after 1.28; chart skin hue drift deg 0.079; astronaut change rmse 8.51; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 73.36; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 2.98; astronaut clip high before pct 0.861; astronaut clip high after pct 1.27; astronaut clip low before pct 12.36; astronaut clip low after pct 11.27; astronaut skin hue drift deg 0.237; coffee change rmse 10.11; coffee mean luma before 98.31; coffee mean luma after 104; coffee contrast before 58.28; coffee contrast after 54.88; coffee saturation before 0.727; coffee saturation after 0.720; coffee warmth shift 9.15; coffee clip high before pct 0.270; coffee clip high after pct 0.676; coffee clip low before pct 0; coffee clip low after pct 0.006; coffee skin hue drift deg 0.066; chelsea change rmse 3.65; chelsea mean luma before 117; chelsea mean luma after 119; chelsea contrast before 32.14; chelsea contrast after 30.11; chelsea saturation before 0.432; chelsea saturation after 0.430; chelsea warmth shift 0.963; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.021; rocket change rmse 14.70; rocket mean luma before 56.39; rocket mean luma after 68.21; rocket contrast before 32.30; rocket contrast after 30.34; rocket saturation before 0.623; rocket saturation after 0.591; rocket warmth shift -10.02; rocket clip high before pct 0.298; rocket clip high after pct 0.367; rocket clip low before pct 0.090; rocket clip low after pct 0.043; rocket skin hue drift deg 2.25; gpu vs reference psnr db 93.34; memory java mb 47.38; memory java change mb -6.26; memory native mb 319; memory native change mb 0.002; screen frames 103; screen dropped frames 8; screen longest frame ms 66.67
- **Remark:** Settings: Shadows 50, Noise reduction 60, Colour noise 60, Sharpening 40
- **Pictures:** images/DEV-MIX-05_results.png (1109 x 160 px, 306 KB)

#### DEV-MIX-06: Combined edit: Black and white

- **Status:** Pass, 2005 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:11:05
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Black & white 1; Contrast 30; Red 30; Blue -30
- **Steps:** 1. Set Black & white 1, Contrast 30, Red 30, Blue -30 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Black and white: 5 of 5 pictures fine (chart: change 33.5, brightness 125 to 128, contrast 74 to 78, saturation 0.18 to 0.00)
- **Timings:** render chart 231 ms; render astronaut 417 ms; render coffee 296 ms; render chelsea 234 ms; render rocket 291 ms
- **Measured:** chart change rmse 33.52; chart mean luma before 125; chart mean luma after 128; chart contrast before 73.52; chart contrast after 78.48; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.086; chart clip low before pct 0.095; chart clip low after pct 0.124; chart highlight detail kept pct 79.25; chart shadow detail kept pct 75.31; chart ramp step before 1.00; chart ramp step after 1.45; astronaut change rmse 34.68; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 79.55; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.729; astronaut clip low before pct 12.36; astronaut clip low after pct 13.00; coffee change rmse 51.09; coffee mean luma before 98.31; coffee mean luma after 110; coffee contrast before 58.28; coffee contrast after 60.20; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.049; coffee clip low before pct 0; coffee clip low after pct 0.002; chelsea change rmse 27.81; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 36.63; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 26.37; rocket mean luma before 56.39; rocket mean luma after 51.20; rocket contrast before 32.30; rocket contrast after 34.25; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.015; rocket clip low before pct 0.090; rocket clip low after pct 0.148; gpu vs reference psnr db 56.61; memory java mb 38.37; memory java change mb -9.08; memory native mb 319; memory native change mb -0.003; screen frames 91; screen dropped frames 6; screen longest frame ms 50.00
- **Remark:** Settings: Black & white 1, Contrast 30, Red 30, Blue -30
- **Pictures:** images/DEV-MIX-06_results.png (1109 x 160 px, 184 KB)

#### DEV-MIX-07: Combined edit: Strong (stress)

- **Status:** Warning, 2333 ms
- **Area:** Editor sliders
- **Started:** 2026-12-28 16:11:07
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure 2; Contrast 100; Saturation 100; Clarity 100; Dehaze 100
- **Steps:** 1. Set Exposure 2, Contrast 100, Saturation 100, Clarity 100, Dehaze 100 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Strong (stress): 0 of 5 pictures fine (chart: change 58.6, brightness 125 to 170, contrast 74 to 94, saturation 0.18 to 0.18)
- **Timings:** render chart 254 ms; render astronaut 440 ms; render coffee 316 ms; render chelsea 245 ms; render rocket 307 ms
- **Measured:** chart change rmse 58.60; chart mean luma before 125; chart mean luma after 170; chart contrast before 73.52; chart contrast after 93.94; chart saturation before 0.183; chart saturation after 0.180; chart warmth shift 7.96; chart clip high before pct 0.063; chart clip high after pct 54.66; chart clip low before pct 0.095; chart clip low after pct 5.00; chart highlight detail kept pct 0.000; chart shadow detail kept pct 73.78; chart ramp step before 1.00; chart ramp step after 10.72; chart skin hue drift deg 0.455; astronaut change rmse 58.39; astronaut mean luma before 113; astronaut mean luma after 157; astronaut contrast before 75.37; astronaut contrast after 97.02; astronaut saturation before 0.357; astronaut saturation after 0.334; astronaut warmth shift 2.99; astronaut clip high before pct 0.861; astronaut clip high after pct 63.29; astronaut clip low before pct 12.36; astronaut clip low after pct 13.81; astronaut skin hue drift deg 0.903; coffee change rmse 60.97; coffee mean luma before 98.31; coffee mean luma after 145; coffee contrast before 58.28; coffee contrast after 71.97; coffee saturation before 0.727; coffee saturation after 0.600; coffee warmth shift 6.19; coffee clip high before pct 0.270; coffee clip high after pct 76.06; coffee clip low before pct 0; coffee clip low after pct 0.066; coffee skin hue drift deg 2.14; chelsea change rmse 80.55; chelsea mean luma before 117; chelsea mean luma after 194; chelsea contrast before 32.14; chelsea contrast after 41.60; chelsea saturation before 0.432; chelsea saturation after 0.431; chelsea warmth shift 39.54; chelsea clip high before pct 0; chelsea clip high after pct 85.65; chelsea clip low before pct 0; chelsea clip low after pct 0.016; chelsea skin hue drift deg 0.208; rocket change rmse 54.93; rocket mean luma before 56.39; rocket mean luma after 82.82; rocket contrast before 32.30; rocket contrast after 59.69; rocket saturation before 0.623; rocket saturation after 0.802; rocket warmth shift -53.49; rocket clip high before pct 0.298; rocket clip high after pct 19.87; rocket clip low before pct 0.090; rocket clip low after pct 0.313; rocket skin hue drift deg 1.15; gpu vs reference psnr db 87.90; memory java mb 62.53; memory java change mb 24.12; memory native mb 319; memory native change mb 0.007; screen frames 98; screen dropped frames 7; screen longest frame ms 50.00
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

- **Status:** Pass, 748 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:09
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Exposure; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Exposure at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter overall
- **Actual:** Exposure works: brighter overall, 53.72 at the low end to 198.59 at the high end
- **Timings:** render low 446 ms; render mid 122 ms; render high 127 ms
- **Measured:** measure low 53.72; measure mid 167; measure high 199; rmse low vs source 80.20; rmse high vs source 86.94; mean luma source 125; mean luma mid 167; clip high mid pct 37.77; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 1.37; memory java mb 56.56; memory java change mb -6.01; memory native mb 315; memory native change mb -4.28; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** At the high end 64% of the picture is clipped white
- **Remark:** Ran on the editor in 44 ms
- **Pictures:** images/TOOL-01_low_mid_high.png (647 x 160 px, 55 KB)

#### TOOL-02: Tool Exposure (painted)

- **Status:** Pass, 315 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Exposure; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Exposure over the left half of the chart 3. Apply Exposure at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Exposure changes only the painted half
- **Actual:** Exposure painted at 100: change 87.5 inside, 0.00 outside
- **Timings:** render 237 ms
- **Measured:** change inside 87.54; change outside 0; render ms 100; memory java mb 65.87; memory java change mb 9.28; memory native mb 315; memory native change mb 0.460; screen frames 14; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 100 ms
- **Pictures:** images/TOOL-02_before_after.png (430 x 160 px, 29 KB)

#### TOOL-03: Tool Brightness

- **Status:** Pass, 609 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Brightness; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Brightness at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter overall
- **Actual:** Brightness works: brighter overall, 77.23 at the low end to 173.76 at the high end
- **Timings:** render low 241 ms; render mid 163 ms; render high 157 ms
- **Measured:** measure low 77.23; measure mid 150; measure high 174; rmse low vs source 53.26; rmse high vs source 53.01; mean luma source 125; mean luma mid 150; clip high mid pct 3.21; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.153; memory java mb 46.75; memory java change mb -19.16; memory native mb 315; memory native change mb -0.028; screen frames 34; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 69 ms
- **Pictures:** images/TOOL-03_low_mid_high.png (647 x 160 px, 54 KB)

#### TOOL-04: Tool Brightness (painted)

- **Status:** Pass, 246 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:11
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Brightness; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Brightness over the left half of the chart 3. Apply Brightness at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Brightness changes only the painted half
- **Actual:** Brightness painted at 100: change 51.7 inside, 0.00 outside
- **Timings:** render 210 ms
- **Measured:** change inside 51.74; change outside 0; render ms 67; memory java mb 56.00; memory java change mb 9.22; memory native mb 316; memory native change mb 0.459; screen frames 13; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 67 ms
- **Pictures:** images/TOOL-04_before_after.png (430 x 160 px, 29 KB)

#### TOOL-05: Tool Contrast

- **Status:** Pass, 542 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:11
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contrast; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Contrast at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more contrast
- **Actual:** Contrast works: more contrast, 40.55 at the low end to 88.78 at the high end
- **Timings:** render low 185 ms; render mid 164 ms; render high 150 ms
- **Measured:** measure low 40.55; measure mid 80.89; measure high 88.78; rmse low vs source 33.13; rmse high vs source 19.35; mean luma source 125; mean luma mid 126; clip high mid pct 0; clip low mid pct 0.190; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.137; memory java mb 47.79; memory java change mb -8.24; memory native mb 315; memory native change mb -0.439; screen frames 30; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 67 ms
- **Pictures:** images/TOOL-05_low_mid_high.png (647 x 160 px, 58 KB)

#### TOOL-06: Tool Contrast (painted)

- **Status:** Pass, 259 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:11
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contrast; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Contrast over the left half of the chart 3. Apply Contrast at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Contrast changes only the painted half
- **Actual:** Contrast painted at 100: change 22.8 inside, 0.00 outside
- **Timings:** render 224 ms
- **Measured:** change inside 22.79; change outside 0; render ms 73; memory java mb 57.00; memory java change mb 9.18; memory native mb 316; memory native change mb 0.459; screen frames 11; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Ran on the editor in 73 ms
- **Pictures:** images/TOOL-06_before_after.png (430 x 160 px, 29 KB)

#### TOOL-07: Tool Highlights

- **Status:** Pass, 809 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:12
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Highlights; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Highlights at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Highlights works: brighter in its tones, 142.84 at the low end to 244.87 at the high end
- **Timings:** render low 353 ms; render mid 197 ms; render high 215 ms
- **Measured:** measure low 143; measure mid 235; measure high 245; rmse low vs source 41.44; rmse high vs source 17.71; mean luma source 125; mean luma mid 131; clip high mid pct 10.20; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.86; skin hue drift mid deg 0.084; memory java mb 60.34; memory java change mb 3.30; memory native mb 315; memory native change mb -0.903; screen frames 47; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 132 ms
- **Pictures:** images/TOOL-07_low_mid_high.png (647 x 160 px, 59 KB)

#### TOOL-08: Tool Highlights (painted)

- **Status:** Pass, 305 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:12
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Highlights; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Highlights over the left half of the chart 3. Apply Highlights at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Highlights changes only the painted half
- **Actual:** Highlights painted at 100: change 23.4 inside, 0.00 outside
- **Timings:** render 271 ms
- **Measured:** change inside 23.36; change outside 0; render ms 121; memory java mb 43.43; memory java change mb -16.94; memory native mb 315; memory native change mb -0.015; screen frames 18; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 121 ms
- **Pictures:** images/TOOL-08_before_after.png (430 x 160 px, 28 KB)

#### TOOL-09: Tool Shadows

- **Status:** Pass, 749 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:13
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Shadows; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Shadows at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Shadows works: brighter in its tones, 22.57 at the low end to 57.02 at the high end
- **Timings:** render low 279 ms; render mid 217 ms; render high 212 ms
- **Measured:** measure low 22.57; measure mid 44.07; measure high 57.02; rmse low vs source 7.32; rmse high vs source 14.04; mean luma source 125; mean luma mid 128; clip high mid pct 0; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2; skin hue drift mid deg 0.001; memory java mb 54.12; memory java change mb 10.65; memory native mb 315; memory native change mb 0.001; screen frames 41; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 132 ms
- **Pictures:** images/TOOL-09_low_mid_high.png (647 x 160 px, 50 KB)

#### TOOL-10: Tool Shadows (painted)

- **Status:** Pass, 296 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:14
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Shadows; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Shadows over the left half of the chart 3. Apply Shadows at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Shadows changes only the painted half
- **Actual:** Shadows painted at 100: change 15.4 inside, 0.00 outside
- **Timings:** render 256 ms
- **Measured:** change inside 15.41; change outside 0; render ms 94; memory java mb 44.83; memory java change mb -9.32; memory native mb 315; memory native change mb 0.022; screen frames 15; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 94 ms
- **Pictures:** images/TOOL-10_before_after.png (430 x 160 px, 28 KB)

#### TOOL-11: Tool Whites

- **Status:** Pass, 537 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:14
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whites; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Whites at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Whites works: brighter in its tones, 180.43 at the low end to 251.21 at the high end
- **Timings:** render low 224 ms; render mid 136 ms; render high 134 ms
- **Measured:** measure low 180; measure mid 244; measure high 251; rmse low vs source 23.26; rmse high vs source 15.56; mean luma source 125; mean luma mid 130; clip high mid pct 10.20; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.249; memory java mb 62.16; memory java change mb 17.30; memory native mb 316; memory native change mb 1.35; screen frames 31; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 51 ms
- **Pictures:** images/TOOL-11_low_mid_high.png (647 x 160 px, 52 KB)

#### TOOL-12: Tool Whites (painted)

- **Status:** Pass, 269 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:14
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whites; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Whites over the left half of the chart 3. Apply Whites at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Whites changes only the painted half
- **Actual:** Whites painted at 100: change 21.0 inside, 0.00 outside
- **Timings:** render 233 ms
- **Measured:** change inside 20.98; change outside 0; render ms 60; memory java mb 45.05; memory java change mb -17.18; memory native mb 315; memory native change mb -0.903; screen frames 14; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 60 ms
- **Pictures:** images/TOOL-12_before_after.png (430 x 160 px, 26 KB)

#### TOOL-13: Tool Blacks

- **Status:** Pass, 563 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Blacks; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Blacks at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Blacks works: brighter in its tones, 12.32 at the low end to 48.85 at the high end
- **Timings:** render low 248 ms; render mid 131 ms; render high 131 ms
- **Measured:** measure low 12.32; measure mid 39.10; measure high 48.85; rmse low vs source 10.24; rmse high vs source 10.53; mean luma source 125; mean luma mid 127; clip high mid pct 0; clip low mid pct 0; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.108; memory java mb 38.05; memory java change mb -7.03; memory native mb 315; memory native change mb -0.435; screen frames 27; screen dropped frames 4; screen longest frame ms 83.32
- **Remark:** Ran on the editor in 50 ms
- **Pictures:** images/TOOL-13_low_mid_high.png (647 x 160 px, 40 KB)

#### TOOL-14: Tool Blacks (painted)

- **Status:** Pass, 251 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Blacks; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Blacks over the left half of the chart 3. Apply Blacks at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Blacks changes only the painted half
- **Actual:** Blacks painted at 100: change 8.1 inside, 0.00 outside
- **Timings:** render 217 ms
- **Measured:** change inside 8.08; change outside 0; render ms 60; memory java mb 47.37; memory java change mb 9.28; memory native mb 315; memory native change mb 0.459; screen frames 14; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 60 ms
- **Pictures:** images/TOOL-14_before_after.png (430 x 160 px, 26 KB)

#### TOOL-15: Tool Temperature

- **Status:** Pass, 486 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Temperature; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Temperature at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets warmer (more red than blue)
- **Actual:** Temperature works: warmer (more red than blue), -22.66 at the low end to 44.10 at the high end
- **Timings:** render low 211 ms; render mid 121 ms; render high 114 ms
- **Measured:** measure low -22.66; measure mid 27.62; measure high 44.10; rmse low vs source 17.03; rmse high vs source 17.25; mean luma source 125; mean luma mid 124; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21; memory java mb 35.29; memory java change mb -12.11; memory native mb 317; memory native change mb 1.34; screen frames 28; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 33 ms
- **Pictures:** images/TOOL-15_low_mid_high.png (647 x 160 px, 54 KB)

#### TOOL-16: Tool Temperature (painted)

- **Status:** Pass, 235 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:16
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Temperature; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Temperature over the left half of the chart 3. Apply Temperature at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Temperature changes only the painted half
- **Actual:** Temperature painted at 100: change 16.3 inside, 0.00 outside
- **Timings:** render 197 ms
- **Measured:** change inside 16.32; change outside 0; render ms 53; memory java mb 44.67; memory java change mb 9.35; memory native mb 315; memory native change mb -1.36; screen frames 13; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 53 ms
- **Pictures:** images/TOOL-16_before_after.png (430 x 160 px, 29 KB)

#### TOOL-17: Tool Tint

- **Status:** Pass, 453 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:16
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Tint; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Tint at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more magenta, less green
- **Actual:** Tint works: more magenta, less green, -31.59 at the low end to 18.84 at the high end
- **Timings:** render low 178 ms; render mid 114 ms; render high 115 ms
- **Measured:** measure low -31.59; measure mid 6.91; measure high 18.84; rmse low vs source 19.69; rmse high vs source 16.63; mean luma source 125; mean luma mid 124; clip high mid pct 4.85; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21; memory java mb 37.50; memory java change mb -7.20; memory native mb 315; memory native change mb -0.436; screen frames 24; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 34 ms
- **Pictures:** images/TOOL-17_low_mid_high.png (647 x 160 px, 56 KB)

#### TOOL-18: Tool Tint (painted)

- **Status:** Pass, 257 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:17
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Tint; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Tint over the left half of the chart 3. Apply Tint at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Tint changes only the painted half
- **Actual:** Tint painted at 100: change 16.0 inside, 0.00 outside
- **Timings:** render 222 ms
- **Measured:** change inside 15.97; change outside 0; render ms 51; memory java mb 46.82; memory java change mb 9.28; memory native mb 315; memory native change mb 0.459; screen frames 14; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 51 ms
- **Pictures:** images/TOOL-18_before_after.png (430 x 160 px, 29 KB)

#### TOOL-19: Tool Vibrance

- **Status:** Pass, 702 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:17
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vibrance; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Vibrance at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets stronger colours
- **Actual:** Vibrance works: stronger colours, 0.03 at the low end to 0.29 at the high end
- **Timings:** render low 265 ms; render mid 181 ms; render high 199 ms
- **Measured:** measure low 0.032; measure mid 0.235; measure high 0.286; rmse low vs source 26.50; rmse high vs source 19.50; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 42.92; memory java change mb -3.93; memory native mb 315; memory native change mb -0.474; screen frames 37; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 114 ms
- **Pictures:** images/TOOL-19_low_mid_high.png (647 x 160 px, 55 KB)

#### TOOL-20: Tool Vibrance (painted)

- **Status:** Pass, 320 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vibrance; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Vibrance over the left half of the chart 3. Apply Vibrance at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Vibrance changes only the painted half
- **Actual:** Vibrance painted at 100: change 13.6 inside, 0.00 outside
- **Timings:** render 286 ms
- **Measured:** change inside 13.56; change outside 0; render ms 86; memory java mb 52.24; memory java change mb 9.29; memory native mb 315; memory native change mb 0.459; screen frames 14; screen dropped frames 4; screen longest frame ms 83.33
- **Remark:** Ran on the editor in 86 ms
- **Pictures:** images/TOOL-20_before_after.png (430 x 160 px, 27 KB)

#### TOOL-21: Tool Saturation

- **Status:** Pass, 541 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Saturation; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Saturation at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets stronger colours
- **Actual:** Saturation works: stronger colours, 0.00 at the low end to 0.31 at the high end
- **Timings:** render low 208 ms; render mid 140 ms; render high 155 ms
- **Measured:** measure low 0; measure mid 0.272; measure high 0.310; rmse low vs source 30.50; rmse high vs source 22.72; mean luma source 125; mean luma mid 122; clip high mid pct 1.67; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 45.38; memory java change mb -6.86; memory native mb 315; memory native change mb -0.439; screen frames 31; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 71 ms
- **Pictures:** images/TOOL-21_low_mid_high.png (647 x 160 px, 51 KB)

#### TOOL-22: Tool Saturation (painted)

- **Status:** Pass, 261 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:18
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Saturation; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Saturation over the left half of the chart 3. Apply Saturation at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Saturation changes only the painted half
- **Actual:** Saturation painted at 100: change 21.1 inside, 0.00 outside
- **Timings:** render 225 ms
- **Measured:** change inside 21.13; change outside 0; render ms 65; memory java mb 54.66; memory java change mb 9.25; memory native mb 315; memory native change mb 0.459; screen frames 12; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 65 ms
- **Pictures:** images/TOOL-22_before_after.png (430 x 160 px, 27 KB)

#### TOOL-23: Tool Texture

- **Status:** Pass, 728 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:19
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Texture; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Texture at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Texture works: more fine detail, 86.16 at the low end to 116.91 at the high end
- **Timings:** render low 372 ms; render mid 157 ms; render high 155 ms
- **Measured:** measure low 86.16; measure mid 114; measure high 117; rmse low vs source 2.14; rmse high vs source 11.46; mean luma source 125; mean luma mid 127; clip high mid pct 0.445; clip low mid pct 0.096; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.016; memory java mb 57.15; memory java change mb 2.46; memory native mb 316; memory native change mb 0.413; screen frames 40; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 72 ms
- **Pictures:** images/TOOL-23_low_mid_high.png (647 x 160 px, 63 KB)

#### TOOL-24: Tool Texture (painted)

- **Status:** Pass, 267 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:19
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Texture; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Texture over the left half of the chart 3. Apply Texture at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Texture changes only the painted half
- **Actual:** Texture painted at 100: change 17.9 inside, 0.00 outside
- **Timings:** render 227 ms
- **Measured:** change inside 17.94; change outside 0; render ms 76; memory java mb 44.56; memory java change mb -12.63; memory native mb 315; memory native change mb -0.875; screen frames 14; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 76 ms
- **Pictures:** images/TOOL-24_before_after.png (430 x 160 px, 30 KB)

#### TOOL-25: Tool Clarity

- **Status:** Pass, 831 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Clarity; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Clarity at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Clarity works: more fine detail, 86.24 at the low end to 90.08 at the high end
- **Timings:** render low 339 ms; render mid 209 ms; render high 219 ms
- **Measured:** measure low 86.24; measure mid 88.90; measure high 90.08; rmse low vs source 1.75; rmse high vs source 1.76; mean luma source 125; mean luma mid 125; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.011; memory java mb 35.89; memory java change mb -8.70; memory native mb 315; memory native change mb -0.017; screen frames 47; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 132 ms
- **Pictures:** images/TOOL-25_low_mid_high.png (647 x 160 px, 58 KB)

#### TOOL-26: Tool Clarity (painted)

- **Status:** Pass, 274 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:21
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Clarity; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Clarity over the left half of the chart 3. Apply Clarity at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Clarity changes only the painted half
- **Actual:** Clarity painted at 100: change 1.6 inside, 0.00 outside
- **Timings:** render 239 ms
- **Measured:** change inside 1.55; change outside 0; render ms 104; memory java mb 50.71; memory java change mb 14.78; memory native mb 315; memory native change mb 0.459; screen frames 14; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 104 ms
- **Pictures:** images/TOOL-26_before_after.png (430 x 160 px, 28 KB)

#### TOOL-27: Tool Dehaze

- **Status:** Pass, 660 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:21
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dehaze; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Dehaze at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more contrast
- **Actual:** Dehaze works: more contrast, 59.59 at the low end to 73.28 at the high end
- **Timings:** render low 251 ms; render mid 163 ms; render high 186 ms
- **Measured:** measure low 59.59; measure mid 75.47; measure high 73.28; rmse low vs source 36.55; rmse high vs source 59.37; mean luma source 125; mean luma mid 108; clip high mid pct 0.063; clip low mid pct 1.88; ramp step source 1.00; ramp step mid 1.79; skin hue drift mid deg 0.012; memory java mb 48.80; memory java change mb -1.93; memory native mb 315; memory native change mb -0.438; screen frames 34; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 99 ms
- **Pictures:** images/TOOL-27_low_mid_high.png (647 x 160 px, 72 KB)

#### TOOL-28: Tool Dehaze (painted)

- **Status:** Pass, 313 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:22
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dehaze; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Dehaze over the left half of the chart 3. Apply Dehaze at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Dehaze changes only the painted half
- **Actual:** Dehaze painted at 100: change 41.4 inside, 0.00 outside
- **Timings:** render 278 ms
- **Measured:** change inside 41.41; change outside 0; render ms 128; memory java mb 50.36; memory java change mb 1.52; memory native mb 315; memory native change mb -0.016; screen frames 17; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 128 ms
- **Pictures:** images/TOOL-28_before_after.png (430 x 160 px, 34 KB)

#### TOOL-29: Tool Sharpen

- **Status:** Pass, 555 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:22
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Sharpen; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Sharpen at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Sharpen works: more fine detail, 88.10 at the low end to 144.52 at the high end
- **Timings:** render low 140 ms; render mid 234 ms; render high 134 ms
- **Measured:** measure low 88.10; measure mid 142; measure high 145; rmse low vs source 0; rmse high vs source 14.88; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0; memory java mb 51.99; memory java change mb 1.59; memory native mb 315; memory native change mb 0.019; screen frames 32; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 52 ms
- **Pictures:** images/TOOL-29_low_mid_high.png (647 x 160 px, 63 KB)

#### TOOL-30: Tool Sharpen (painted)

- **Status:** Pass, 231 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:22
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Sharpen; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Sharpen over the left half of the chart 3. Apply Sharpen at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Sharpen changes only the painted half
- **Actual:** Sharpen painted at 60: change 22.7 inside, 0.00 outside
- **Timings:** render 187 ms
- **Measured:** change inside 22.68; change outside 0; render ms 64; memory java mb 36.84; memory java change mb -15.18; memory native mb 315; memory native change mb 0.447; screen frames 10; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 64 ms
- **Pictures:** images/TOOL-30_before_after.png (430 x 160 px, 30 KB)

#### TOOL-31: Tool Noise

- **Status:** Pass, 457 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Noise; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Noise at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets less noise in the noisy patch
- **Actual:** Noise works: less noise in the noisy patch, -8.15 at the low end to -3.92 at the high end
- **Timings:** render low 156 ms; render mid 121 ms; render high 136 ms
- **Measured:** measure low -8.15; measure mid -6.73; measure high -3.92; rmse low vs source 0; rmse high vs source 2.28; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.093; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0; memory java mb 36.87; memory java change mb -0.004; memory native mb 315; memory native change mb -0.444; screen frames 26; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 39 ms
- **Pictures:** images/TOOL-31_low_mid_high.png (647 x 160 px, 54 KB)

#### TOOL-32: Tool Noise (painted)

- **Status:** Pass, 343 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Noise; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Noise over the left half of the chart 3. Apply Noise at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Noise changes only the painted half
- **Actual:** Noise painted at 60: change 1.3 inside, 0.00 outside
- **Timings:** render 215 ms
- **Measured:** change inside 1.35; change outside 0; render ms 53; memory java mb 49.96; memory java change mb 13.05; memory native mb 315; memory native change mb 0.459; screen frames 14; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 53 ms
- **Pictures:** images/TOOL-32_before_after.png (430 x 160 px, 79 KB)

#### TOOL-33: Tool Colour noise

- **Status:** Pass, 505 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Colour noise; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Colour noise at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets less colour noise in the noisy patch
- **Actual:** Colour noise works: less colour noise in the noisy patch, -5.22 at the low end to -1.33 at the high end
- **Timings:** render low 170 ms; render mid 152 ms; render high 143 ms
- **Measured:** measure low -5.22; measure mid -3.00; measure high -1.33; rmse low vs source 0; rmse high vs source 1.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.042; memory java mb 57.22; memory java change mb 7.23; memory native mb 315; memory native change mb -0.455; screen frames 26; screen dropped frames 3; screen longest frame ms 66.67
- **Remark:** Ran on the editor in 60 ms
- **Pictures:** images/TOOL-33_low_mid_high.png (647 x 160 px, 52 KB)

#### TOOL-34: Tool Colour noise (painted)

- **Status:** Pass, 386 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:24
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Colour noise; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Colour noise over the left half of the chart 3. Apply Colour noise at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Colour noise changes only the painted half
- **Actual:** Colour noise painted at 60: change 6.3 inside, 0.00 outside
- **Timings:** render 227 ms
- **Measured:** change inside 6.32; change outside 0; render ms 76; memory java mb 43.72; memory java change mb -13.53; memory native mb 315; memory native change mb -0.016; screen frames 15; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 76 ms
- **Pictures:** images/TOOL-34_before_after.png (430 x 160 px, 123 KB)

#### TOOL-35: Tool Vignette

- **Status:** Pass, 621 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:24
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vignette; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Vignette at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets lighter corners
- **Actual:** Vignette works: lighter corners, 62.81 at the low end to 112.44 at the high end
- **Timings:** render low 287 ms; render mid 144 ms; render high 144 ms
- **Measured:** measure low 62.81; measure mid 106; measure high 112; rmse low vs source 20.06; rmse high vs source 11.91; mean luma source 125; mean luma mid 128; clip high mid pct 1.22; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.31; skin hue drift mid deg 0.004; memory java mb 60.71; memory java change mb 16.95; memory native mb 316; memory native change mb 1.35; screen frames 35; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 59 ms
- **Pictures:** images/TOOL-35_low_mid_high.png (647 x 160 px, 65 KB)

#### TOOL-36: Tool Grain

- **Status:** Pass, 480 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:25
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Grain; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Grain at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more grain on the flat grey patch
- **Actual:** Grain works: more grain on the flat grey patch, 0.00 at the low end to 4.51 at the high end
- **Timings:** render low 162 ms; render mid 135 ms; render high 132 ms
- **Measured:** measure low 0; measure mid 2.28; measure high 4.51; rmse low vs source 0; rmse high vs source 3.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.149; clip low mid pct 0.086; ramp step source 1.00; ramp step mid 2.14; skin hue drift mid deg 0.000; memory java mb 52.27; memory java change mb -8.47; memory native mb 316; memory native change mb -0.438; screen frames 27; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 49 ms
- **Pictures:** images/TOOL-36_low_mid_high.png (647 x 160 px, 98 KB)

#### TOOL-37: Tool Defringe

- **Status:** Pass, 462 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:25
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Defringe; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Defringe at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Defringe changed the chart (change 3.82)
- **Timings:** render low 153 ms; render mid 152 ms; render high 122 ms
- **Measured:** measure low 0; measure mid 1.91; measure high 3.82; rmse low vs source 0; rmse high vs source 3.82; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 53.75; memory java change mb 1.45; memory native mb 315; memory native change mb -0.910; screen frames 25; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 39 ms
- **Pictures:** images/TOOL-37_low_mid_high.png (647 x 160 px, 23 KB)

#### TOOL-38: Tool Defringe (painted)

- **Status:** Pass, 325 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:26
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Defringe; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Defringe over the left half of the chart 3. Apply Defringe at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Defringe changes only the painted half
- **Actual:** Defringe painted at 60: change 23.5 inside, 0.00 outside
- **Timings:** render 229 ms
- **Measured:** change inside 23.54; change outside 0; render ms 56; memory java mb 42.23; memory java change mb -11.55; memory native mb 315; memory native change mb 0.019; screen frames 14; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 56 ms
- **Pictures:** images/TOOL-38_before_after.png (430 x 160 px, 21 KB)

#### TOOL-39: Tool Halation

- **Status:** Pass, 477 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:26
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Halation; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Halation at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Halation changed the chart (change 7.45)
- **Timings:** render low 132 ms; render mid 152 ms; render high 151 ms
- **Measured:** measure low 0; measure mid 4.61; measure high 7.45; rmse low vs source 0; rmse high vs source 7.45; mean luma source 125; mean luma mid 126; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21; memory java mb 55.14; memory java change mb 12.88; memory native mb 315; memory native change mb -0.011; screen frames 27; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 69 ms
- **Pictures:** images/TOOL-39_low_mid_high.png (647 x 160 px, 26 KB)

#### TOOL-40: Tool Moiré

- **Status:** Pass, 411 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Moiré; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Moiré at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Moiré changed the chart (change 3.44)
- **Timings:** render low 127 ms; render mid 121 ms; render high 120 ms
- **Measured:** measure low 0; measure mid 1.79; measure high 3.44; rmse low vs source 0; rmse high vs source 3.44; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; memory java mb 45.89; memory java change mb 10.53; memory native mb 315; memory native change mb -0.001; screen frames 22; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 39 ms
- **Pictures:** images/TOOL-40_low_mid_high.png (647 x 160 px, 34 KB)

#### TOOL-41: Tool Moiré (painted)

- **Status:** Pass, 234 ms
- **Area:** Editor tools
- **Started:** 2026-12-28 16:11:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Moiré; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Moiré over the left half of the chart 3. Apply Moiré at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Moiré changes only the painted half
- **Actual:** Moiré painted at 60: change 1.5 inside, 0.00 outside
- **Timings:** render 199 ms
- **Measured:** change inside 1.50; change outside 0; render ms 60; memory java mb 48.86; memory java change mb 2.94; memory native mb 315; memory native change mb 0.453; screen frames 11; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 60 ms
- **Pictures:** images/TOOL-41_before_after.png (430 x 160 px, 23 KB)

### Portrait tools

#### POR-01: Smooth (Auto)

- **Status:** Warning, 5550 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Smooth; kind portrait; mode Auto; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Smooth at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Smooth changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Smooth: blotchiness 89%-105% gone, pores kept 59% (at 55, 369 px face)
- **Timings:** prepare 307 ms; render 2456 ms; render clean 1986 ms
- **Measured:** blotchiness on the left cheek removed pct 89.48; blotchiness on the right cheek removed pct 98.01; blotchiness on the forehead removed pct 105; pores kept pct 59.16; face shape change levels 1.81; eyes change levels 0.025; background change levels 0; faces 2; render ms 1892; memory java mb 67.90; memory java change mb 19.01; memory native mb 317; memory native change mb 1.65; screen frames 265; screen dropped frames 2; screen longest frame ms 50.00
- **Problem:** The face's light and shade changed by 1.8 levels: it looks flatter
- **Remark:** Ran on the editor in 1892 ms
- **Remark:** 2 of 2 faces
- **Pictures:** images/POR-01_clean_flaw_after.png (1514 x 560 px, 475 KB)

#### POR-02: Smooth (Manual)

- **Status:** Pass, 2356 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:33
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Smooth; kind portrait; mode Manual; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Smooth at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Smooth changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Smooth: blotchiness 60%-81% gone, pores kept 81% (painted, 369 px face)
- **Timings:** prepare 133 ms; render 970 ms; render clean 784 ms
- **Measured:** blotchiness on the left cheek removed pct 59.74; blotchiness on the right cheek removed pct 73.97; blotchiness on the forehead removed pct 81.10; pores kept pct 80.81; face shape change levels 0.415; eyes change levels 0; background change levels 0; faces 2; render ms 423; memory java mb 67.91; memory java change mb -0.029; memory native mb 317; memory native change mb 0.003; screen frames 105; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 423 ms
- **Remark:** Painted area
- **Pictures:** images/POR-02_clean_flaw_after.png (1514 x 560 px, 408 KB)

#### POR-03: Acne (Auto)

- **Status:** Fail, 4612 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:35
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Acne; kind portrait; mode Auto; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Acne at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Acne changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Acne at 70 on a 369 px face: 0%-88% of each of 6 spots removed (mean 43%), skin around them changed at most 0.9 levels
- **Timings:** prepare 150 ms; render 4409 ms
- **Measured:** spots planted 6; spot radius px 4.42; removed min pct 0; removed mean pct 42.98; damage max levels 0.891; background change 0; faces 2; render ms 3870; spot1 removed pct 87.68; spot2 removed pct 0; spot3 removed pct 82.51; spot4 removed pct 87.67; spot5 removed pct 0; spot6 removed pct 0; memory java mb 92.64; memory java change mb 24.70; memory native mb 317; memory native change mb 0.004; screen frames 265; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** 3 of 6 spots were left in place (spot 2: 0%, spot 5: 0%, spot 6: 0% removed)
- **Remark:** Ran on the editor in 3870 ms
- **Remark:** 2 of 2 faces, 1 spot healed
- **Pictures:** images/POR-03_clean_spots_after.png (428 x 860 px, 25 KB)

#### POR-04: Acne (Manual)

- **Status:** Pass, 1368 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:40
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Acne; kind portrait; mode Manual; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Acne at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Acne changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Acne tapped on each spot on a 369 px face: 74%-89% of each of 6 spots removed (mean 83%), skin around them changed at most 0.9 levels
- **Timings:** prepare 133 ms; render 1196 ms
- **Measured:** spots planted 6; spot radius px 4.42; removed min pct 73.74; removed mean pct 82.65; damage max levels 0.896; background change 0; faces 2; render ms 635; spot1 removed pct 87.68; spot2 removed pct 86.59; spot3 removed pct 82.51; spot4 removed pct 88.72; spot5 removed pct 76.67; spot6 removed pct 73.74; memory java mb 75.70; memory java change mb -16.97; memory native mb 317; memory native change mb 0.024; screen frames 72; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 635 ms
- **Remark:** 6 spots healed
- **Pictures:** images/POR-04_clean_spots_after.png (428 x 860 px, 27 KB)

#### POR-05: Skin tone (Auto)

- **Status:** Pass, 5436 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:41
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Skin tone; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Skin tone at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Skin tone changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Skin tone: brown blotches 80%-94% gone (at 50, 369 px face)
- **Timings:** prepare 180 ms; render 2508 ms; render clean 2207 ms
- **Measured:** brown blotches overall removed pct 90.09; brown blotch on the left cheek removed pct 79.79; brown blotch on the right cheek removed pct 94.22; brown blotch on the forehead removed pct 90.88; lips change levels 0.856; eyes change levels 0.061; face colour shift levels 1.25; background change levels 0; faces 2; render ms 1951; memory java mb 85.61; memory java change mb 9.88; memory native mb 317; memory native change mb 0.004; screen frames 282; screen dropped frames 2; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 1951 ms
- **Remark:** 2 of 2 faces
- **Pictures:** images/POR-05_clean_flaw_after.png (1514 x 560 px, 484 KB)

#### POR-06: Skin tone (Manual)

- **Status:** Pass, 2308 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:47
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Skin tone; kind portrait; mode Manual; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Skin tone at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Skin tone changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Skin tone: brown blotches 56%-82% gone (painted, 369 px face)
- **Timings:** prepare 148 ms; render 893 ms; render clean 826 ms
- **Measured:** brown blotches overall removed pct 71.08; brown blotch on the left cheek removed pct 56.00; brown blotch on the right cheek removed pct 81.59; brown blotch on the forehead removed pct 57.97; lips change levels 0; eyes change levels 0; face colour shift levels 0; background change levels 0; faces 2; render ms 369; memory java mb 75.59; memory java change mb -10.06; memory native mb 317; memory native change mb -0.016; screen frames 102; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 369 ms
- **Remark:** Painted area
- **Pictures:** images/POR-06_clean_flaw_after.png (1514 x 560 px, 406 KB)

#### POR-07: Redness (Auto)

- **Status:** Warning, 4697 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:49
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Redness; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Redness at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Redness changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Redness: red patchs 100%-105% gone (at 50, 369 px face)
- **Timings:** prepare 160 ms; render 2141 ms; render clean 1955 ms
- **Measured:** red patches overall removed pct 102; red patch on the left cheek removed pct 105; red patch on the right cheek removed pct 99.73; lips change levels 0.520; eyes change levels 0; face colour shift levels 5.31; background change levels 0; faces 2; render ms 1610; memory java mb 59.88; memory java change mb -15.74; memory native mb 317; memory native change mb 0.002; screen frames 246; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** The whole face's colour shifted by 5.3 levels
- **Remark:** Ran on the editor in 1610 ms
- **Remark:** 2 of 2 faces
- **Pictures:** images/POR-07_clean_flaw_after.png (1514 x 560 px, 433 KB)

#### POR-08: Redness (Manual)

- **Status:** Pass, 2102 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:54
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Redness; kind portrait; mode Manual; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Redness at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Redness changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Redness: red patchs 65%-68% gone (painted, 369 px face)
- **Timings:** prepare 151 ms; render 812 ms; render clean 710 ms
- **Measured:** red patches overall removed pct 66.81; red patch on the left cheek removed pct 64.83; red patch on the right cheek removed pct 68.02; lips change levels 0; eyes change levels 0; face colour shift levels 0; background change levels 0; faces 2; render ms 242; memory java mb 70.31; memory java change mb 10.39; memory native mb 317; memory native change mb 0.020; screen frames 88; screen dropped frames 4; screen longest frame ms 66.67
- **Remark:** Ran on the editor in 242 ms
- **Remark:** Painted area
- **Pictures:** images/POR-08_clean_flaw_after.png (1514 x 560 px, 405 KB)

#### POR-09: Dark circles (Auto)

- **Status:** Pass, 2304 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:56
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dark circles; kind portrait; mode Auto; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Dark circles at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Dark circles changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Under-eye at 55: dark circles 66% and 76% lifted, eyes changed 0.0 levels, cheeks 0.0
- **Timings:** prepare 219 ms; render 1658 ms
- **Measured:** left removed pct 65.93; right removed pct 76.21; eye change max levels 0.036; cheek change max levels 0; eye width px 69.63; faces 2; render ms 1146; memory java mb 80.95; memory java change mb 10.61; memory native mb 317; memory native change mb -0.012; screen frames 99; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 1146 ms
- **Remark:** 2 of 2 faces
- **Pictures:** images/POR-09_clean_circles_after.png (343 x 743 px, 299 KB)

#### POR-10: Dark circles (Manual)

- **Status:** Pass, 1090 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:58
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dark circles; kind portrait; mode Manual; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Dark circles at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Dark circles changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Under-eye painted under both eyes: dark circles 68% and 77% lifted, eyes changed 0.0 levels, cheeks 0.0
- **Timings:** prepare 185 ms; render 643 ms
- **Measured:** left removed pct 67.66; right removed pct 77.16; eye change max levels 0; cheek change max levels 0; eye width px 69.63; faces 2; render ms 107; memory java mb 59.70; memory java change mb -21.29; memory native mb 317; memory native change mb 0.018; screen frames 38; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 107 ms
- **Remark:** Painted area
- **Pictures:** images/POR-10_clean_circles_after.png (343 x 743 px, 298 KB)

#### POR-11: Whiten (Auto)

- **Status:** Warning, 1383 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:11:59
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whiten; kind portrait; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Whiten at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Whiten changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Whiten: 129% of the yellow gone, teeth +7.4 levels (at 45, 369 px face)
- **Timings:** prepare 188 ms; render 808 ms
- **Measured:** yellow on the teeth removed pct 129; lips change levels 3.08; skin around the mouth change levels 0.033; teeth brightness change levels 7.39; background change levels 0; faces 2; render ms 258; memory java mb 63.42; memory java change mb 3.72; memory native mb 317; memory native change mb -0.014; screen frames 48; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** The lips changed by 3.1 levels
- **Remark:** Ran on the editor in 258 ms
- **Remark:** 2 of 2 faces
- **Pictures:** images/POR-11_clean_flaw_after.png (1514 x 560 px, 404 KB)

#### POR-12: Whiten (Manual)

- **Status:** Pass, 1119 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:01
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whiten; kind portrait; mode Manual; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Whiten at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Whiten changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Whiten: 87% of the yellow gone, teeth +3.8 levels (painted, 369 px face)
- **Timings:** prepare 152 ms; render 606 ms
- **Measured:** yellow on the teeth removed pct 87.13; lips change levels 1.12; skin around the mouth change levels 0.011; teeth brightness change levels 3.80; background change levels 0; faces 2; render ms 75; memory java mb 69.89; memory java change mb 6.44; memory native mb 317; memory native change mb 0.022; screen frames 35; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 75 ms
- **Remark:** Painted area
- **Pictures:** images/POR-12_clean_flaw_after.png (1514 x 560 px, 403 KB)

#### POR-13: Eyes (Auto)

- **Status:** Pass, 1290 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:02
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eyes; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Eyes at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eyes changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eyes: detail +52% in the eyes (at 40, 369 px face)
- **Timings:** prepare 127 ms; render 796 ms
- **Measured:** eye detail gain pct 52.01; eye detail gain too much pct 52.01; skin around the eyes change levels 1.90; background change levels 0; faces 2; render ms 255; memory java mb 88.11; memory java change mb 18.19; memory native mb 317; memory native change mb -0.000; screen frames 47; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 255 ms
- **Remark:** 2 of 2 faces
- **Pictures:** images/POR-13_clean_flaw_after.png (1514 x 560 px, 399 KB)

#### POR-14: Eyes (Manual)

- **Status:** Pass, 1078 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:03
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eyes; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Eyes at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eyes changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eyes: detail +27% in the eyes (painted, 369 px face)
- **Timings:** prepare 131 ms; render 573 ms
- **Measured:** eye detail gain pct 26.71; eye detail gain too much pct 26.71; skin around the eyes change levels 0.120; background change levels 0; faces 2; render ms 14; memory java mb 67.07; memory java change mb -21.07; memory native mb 317; memory native change mb 0.004; screen frames 33; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 14 ms
- **Remark:** Painted area
- **Pictures:** images/POR-14_clean_flaw_after.png (1514 x 560 px, 397 KB)

#### POR-15: Eye size (Auto)

- **Status:** Fail, 409 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:04
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eye size; kind reshape; mode Auto; intensity 30%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Eye size at 30% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eye size changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eye size at 30 on 1 face(s): change 3.6 where it worked (0.3% of the photo), background 0.00
- **Timings:** render 313 ms
- **Measured:** change 3.63; change whole photo 0.215; worked area pct 0.347; background change 0; faces 1; render ms 19; memory java mb 45.98; memory java change mb -21.12; memory native mb 316; memory native change mb -1.40; screen frames 19; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** Only 0.347% of the photo changed by more than 3 levels: under what anyone sees
- **Remark:** Ran on the editor in 19 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-15_before_after.png (324 x 160 px, 56 KB)

#### POR-16: Slim (Auto)

- **Status:** Pass, 463 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:05
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Slim; kind reshape; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Slim at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Slim changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Slim at 35 on 1 face(s): change 5.5 where it worked (3.8% of the photo), background 0.00
- **Timings:** render 423 ms
- **Measured:** change 5.45; change whole photo 1.07; worked area pct 3.83; background change 0; faces 1; render ms 153; memory java mb 37.09; memory java change mb -8.93; memory native mb 316; memory native change mb 0.021; screen frames 26; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 153 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-16_before_after.png (324 x 160 px, 57 KB)

#### POR-17: Slim (Manual)

- **Status:** Pass, 347 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:05
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Slim; kind reshape; mode Manual; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Slim at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Slim changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Slim painted at 60: change 26.0 inside, 0.00 outside
- **Timings:** render 293 ms
- **Measured:** change inside 25.99; change outside 0; render ms 7; memory java mb 53.08; memory java change mb 15.99; memory native mb 317; memory native change mb 1.09; screen frames 17; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 7 ms
- **Pictures:** images/POR-17_before_after.png (324 x 160 px, 56 KB)

#### POR-18: Face light (Auto)

- **Status:** Pass, 1575 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:05
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Face light; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Face light at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Face light changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Face light: face +17.3 levels, 0.0% newly white (at 40, 369 px face)
- **Timings:** prepare 124 ms; render 1079 ms
- **Measured:** face lift levels 17.35; newly clipped pct 0; background change levels 0; faces 2; render ms 536; memory java mb 68.34; memory java change mb 15.22; memory native mb 317; memory native change mb 0.303; screen frames 64; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 536 ms
- **Remark:** 2 of 2 faces
- **Pictures:** images/POR-18_clean_flaw_after.png (1514 x 560 px, 491 KB)

#### POR-19: Face light (Manual)

- **Status:** Pass, 1300 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:07
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Face light; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Face light at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Face light changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Face light: face +9.5 levels, 0.0% newly white (painted, 369 px face)
- **Timings:** prepare 138 ms; render 810 ms
- **Measured:** face lift levels 9.49; newly clipped pct 0; background change levels 0; faces 2; render ms 257; memory java mb 74.08; memory java change mb 5.71; memory native mb 317; memory native change mb -0.016; screen frames 49; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 257 ms
- **Remark:** Painted area
- **Pictures:** images/POR-19_clean_flaw_after.png (1514 x 560 px, 447 KB)

#### POR-20: Contour (Auto)

- **Status:** Pass, 376 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:08
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contour; kind portrait; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Contour at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Contour changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Contour at 35 on 1 face(s): change 3.1 where it worked (3.1% of the photo), background 0.00
- **Timings:** render 338 ms
- **Measured:** change 3.10; change whole photo 0.549; worked area pct 3.08; background change 0; faces 1; render ms 33; memory java mb 68.31; memory java change mb -5.80; memory native mb 316; memory native change mb -1.36; screen frames 21; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 33 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-20_before_after.png (324 x 160 px, 57 KB)

#### POR-21: Retouch (Auto)

- **Status:** Pass, 647 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:09
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Retouch; kind portrait; mode Auto; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Retouch at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Retouch changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Retouch at 70 on 1 face(s): change 7.0 where it worked (4.1% of the photo), background 0.00
- **Timings:** render 606 ms
- **Measured:** change 7.00; change whole photo 1.41; worked area pct 4.06; background change 0; faces 1; render ms 317; memory java mb 34.91; memory java change mb -33.44; memory native mb 316; memory native change mb -0.012; screen frames 36; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 317 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-21_before_after.png (324 x 160 px, 58 KB)

#### POR-22: Makeup (Auto)

- **Status:** Pass, 411 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:09
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Makeup; kind portrait; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Makeup at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Makeup changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Makeup at 45 on 1 face(s): change 1.2 where it worked (1.9% of the photo), background 0.00
- **Timings:** render 379 ms
- **Measured:** change 1.21; change whole photo 0.168; worked area pct 1.87; background change 0; faces 1; render ms 74; memory java mb 56.18; memory java change mb 21.20; memory native mb 317; memory native change mb 1.09; screen frames 23; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 74 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-22_before_after.png (324 x 160 px, 56 KB)

#### POR-23: Teeth fix (Auto)

- **Status:** Fail, 356 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Teeth fix; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Teeth fix at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Teeth fix changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Teeth fix at 50 on 1 face(s): change 4.8 where it worked (0.1% of the photo), background 0.00
- **Timings:** render 324 ms
- **Measured:** change 4.77; change whole photo 0.181; worked area pct 0.143; background change 0; faces 1; render ms 36; memory java mb 51.41; memory java change mb -4.80; memory native mb 316; memory native change mb -1.06; screen frames 20; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** Only 0.143% of the photo changed by more than 3 levels: under what anyone sees
- **Remark:** Ran on the editor in 36 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-23_before_after.png (324 x 160 px, 55 KB)

#### POR-24: Hair (Auto)

- **Status:** Pass, 446 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Hair; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Hair at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Hair changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Hair at 50 on 1 face(s): change 2.4 where it worked (9.4% of the photo), background 0.00
- **Timings:** render 412 ms
- **Measured:** change 2.42; change whole photo 0.741; worked area pct 9.40; background change 0; faces 1; render ms 117; memory java mb 48.16; memory java change mb -3.28; memory native mb 316; memory native change mb -0.017; screen frames 26; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 117 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-24_before_after.png (324 x 160 px, 58 KB)

#### POR-25: Firm (Auto)

- **Status:** Pass, 433 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:10
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Firm; kind reshape; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Firm at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Firm changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Firm at 40 on 1 face(s): change 3.4 where it worked (1.9% of the photo), background 0.00
- **Timings:** render 387 ms
- **Measured:** change 3.44; change whole photo 0.475; worked area pct 1.90; background change 0; faces 1; render ms 78; memory java mb 42.95; memory java change mb -5.24; memory native mb 316; memory native change mb 0.020; screen frames 23; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 78 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-25_before_after.png (324 x 160 px, 56 KB)

#### POR-26: Chin (Auto)

- **Status:** Pass, 428 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:11
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Chin; kind reshape; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Chin at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Chin changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Chin at 45 on 1 face(s): change 11.3 where it worked (2.6% of the photo), background 0.00
- **Timings:** render 396 ms
- **Measured:** change 11.31; change whole photo 1.81; worked area pct 2.56; background change 0; faces 1; render ms 99; memory java mb 43.34; memory java change mb 0.360; memory native mb 316; memory native change mb -0.015; screen frames 25; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 99 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-26_before_after.png (324 x 160 px, 57 KB)

#### POR-27: Nose (Auto)

- **Status:** Fail, 360 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:11
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Nose; kind reshape; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Nose at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Nose changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Nose at 35 on 1 face(s): change 2.4 where it worked (0.4% of the photo), background 0.00
- **Timings:** render 327 ms
- **Measured:** change 2.35; change whole photo 0.159; worked area pct 0.449; background change 0; faces 1; render ms 29; memory java mb 56.40; memory java change mb 13.03; memory native mb 317; memory native change mb 1.07; screen frames 21; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** Only 0.449% of the photo changed by more than 3 levels: under what anyone sees
- **Remark:** Ran on the editor in 29 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-27_before_after.png (324 x 160 px, 56 KB)

#### POR-28: Volume (Auto)

- **Status:** Pass, 388 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:12
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Volume; kind reshape; mode Auto; intensity 0%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Volume at 0% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Volume changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Volume at 50 on 1 face(s): change 4.4 where it worked (3.4% of the photo), background 0.00
- **Timings:** render 355 ms
- **Measured:** change 4.36; change whole photo 0.805; worked area pct 3.41; background change 0; faces 1; render ms 59; memory java mb 52.26; memory java change mb -4.17; memory native mb 316; memory native change mb -1.04; screen frames 22; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 59 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-28_before_after.png (324 x 160 px, 57 KB)

#### POR-29: Head (Auto)

- **Status:** Pass, 451 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:12
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Head; kind reshape; mode Auto; intensity 0%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Head at 0% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Head changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Head at 50 on 1 face(s): change 21.3 where it worked (24.6% of the photo), background 0.00
- **Timings:** render 413 ms
- **Measured:** change 21.33; change whole photo 10.58; worked area pct 24.62; background change 0; faces 1; render ms 111; memory java mb 53.92; memory java change mb 1.62; memory native mb 316; memory native change mb 0.003; screen frames 25; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 111 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-29_before_after.png (324 x 160 px, 68 KB)

#### POR-30: Relight (Auto)

- **Status:** Pass, 1689 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:13
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Relight; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Relight at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Relight changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Relight at 50 on 1 face(s): change 10.3 where it worked (5.7% of the photo), background 0.00
- **Timings:** render 1656 ms
- **Measured:** change 10.30; change whole photo 2.46; worked area pct 5.70; background change 0; faces 1; render ms 1320; memory java mb 50.96; memory java change mb -2.99; memory native mb 316; memory native change mb 0.180; screen frames 100; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 1320 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-30_before_after.png (324 x 160 px, 59 KB)

#### POR-31: Body (Manual)

- **Status:** Pass, 403 ms
- **Area:** Portrait tools
- **Started:** 2026-12-28 16:12:14
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Body; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Body at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Body changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Body painted at 60: change 3.7 inside, 0.00 outside
- **Timings:** render 338 ms
- **Measured:** change inside 3.72; change outside 0; render ms 28; memory java mb 47.41; memory java change mb -3.58; memory native mb 316; memory native change mb -0.020; screen frames 21; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 28 ms
- **Pictures:** images/POR-31_before_after.png (324 x 160 px, 56 KB)

### AI tools

#### AI-01: AI tool AI denoise

- **Status:** Skipped, 3 ms
- **Area:** AI tools
- **Started:** 2026-12-28 16:12:15
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI denoise; kind AI; model DENOISE
- **Steps:** 1. Check the model for AI denoise is on the phone (it is never downloaded by the test) 2. Apply AI denoise to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI denoise runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI denoise model is not on this phone
- **Measured:** memory java mb 38.27; memory java change mb 0.033; memory native mb 316; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-02: AI tool AI 2x detail

- **Status:** Skipped, 0 ms
- **Area:** AI tools
- **Started:** 2026-12-28 16:12:15
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI 2x detail; kind AI; model SUPER_RESOLUTION_2X
- **Steps:** 1. Check the model for AI 2x detail is on the phone (it is never downloaded by the test) 2. Apply AI 2x detail to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI 2x detail runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI 2x detail model is not on this phone
- **Measured:** memory java mb 38.30; memory java change mb 0; memory native mb 316; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-03: AI tool AI 4x detail

- **Status:** Skipped, 0 ms
- **Area:** AI tools
- **Started:** 2026-12-28 16:12:15
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI 4x detail; kind AI; model SUPER_RESOLUTION_4X
- **Steps:** 1. Check the model for AI 4x detail is on the phone (it is never downloaded by the test) 2. Apply AI 4x detail to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI 4x detail runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI 4x detail model is not on this phone
- **Measured:** memory java mb 38.36; memory java change mb 0.033; memory native mb 316; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-04: AI tool AI eraser

- **Status:** Skipped, 1 ms
- **Area:** AI tools
- **Started:** 2026-12-28 16:12:15
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI eraser; kind AI; model INPAINT
- **Steps:** 1. Check the model for AI eraser is on the phone (it is never downloaded by the test) 2. Paint a stroke over a small object on the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI eraser runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI eraser model is not on this phone
- **Measured:** memory java mb 38.46; memory java change mb 0; memory native mb 316; memory native change mb -0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-05: Heal (built in)

- **Status:** Pass, 707 ms
- **Area:** AI tools
- **Started:** 2026-12-28 16:12:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Heal; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Paint a stroke over a small detail 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The painted detail is removed cleanly and the rest stays the same
- **Actual:** Heal painted at 100: change 72.7 inside, 0.00 outside
- **Timings:** render 647 ms
- **Measured:** change inside 72.74; change outside 0; render ms 402; memory java mb 40.04; memory java change mb 1.54; memory native mb 316; memory native change mb -0.100; screen frames 39; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Ran on the editor in 402 ms
- **Pictures:** images/AI-05_before_after.png (484 x 160 px, 88 KB)

#### AI-06: Remove (built in)

- **Status:** Pass, 913 ms
- **Area:** AI tools
- **Started:** 2026-12-28 16:12:15
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Remove; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Paint a stroke over a small detail 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The painted detail is removed cleanly and the rest stays the same
- **Actual:** Remove painted at 100: change 75.6 inside, 0.00 outside
- **Timings:** render 854 ms
- **Measured:** change inside 75.64; change outside 0; render ms 621; memory java mb 63.47; memory java change mb 23.43; memory native mb 316; memory native change mb -0.010; screen frames 51; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Ran on the editor in 621 ms
- **Pictures:** images/AI-06_before_after.png (484 x 160 px, 87 KB)

#### AI-07: Lens blur (built in)

- **Status:** Pass, 2703 ms
- **Area:** AI tools
- **Started:** 2026-12-28 16:12:16
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Lens blur; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Apply Lens blur 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The background gets softer and the subject stays sharp
- **Actual:** Lens blur at 70: background 84% softer, overall change 32.0
- **Timings:** render 2667 ms
- **Measured:** change 31.95; background softer share 0.842; render ms 1754; memory java mb 81.70; memory java change mb 18.20; memory native mb 316; memory native change mb 0.300; screen frames 158; screen dropped frames 3; screen longest frame ms 50.00
- **Remark:** Ran on the editor in 1754 ms
- **Pictures:** images/AI-07_before_after.png (324 x 160 px, 82 KB)

### Saving and export

#### EXP-01: Save as JPEG 95

- **Status:** Pass, 480 ms
- **Area:** Saving and export
- **Started:** 2026-12-28 16:12:19
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** format JPEG 95; quality 95; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as JPEG 95 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** JPEG 95: 1.0 MB in 114 ms, decoded in 61 ms, 47.9 dB
- **Timings:** encode 114 ms; decode 61 ms
- **Measured:** bytes 1013618; megabytes 0.967; encode ms 114; decode ms 61; psnr db 47.86; memory java mb 45.47; memory java change mb -36.26; memory native mb 316; memory native change mb 0.006; screen frames 29; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried on a 512 x 341 photo

#### EXP-02: Save as JPEG 80

- **Status:** Pass, 383 ms
- **Area:** Saving and export
- **Started:** 2026-12-28 16:12:19
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format JPEG 80; quality 80; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as JPEG 80 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** JPEG 80: 0.4 MB in 97 ms, decoded in 56 ms, 44.9 dB
- **Timings:** encode 97 ms; decode 56 ms
- **Measured:** bytes 410881; megabytes 0.392; encode ms 97; decode ms 56; psnr db 44.90; memory java mb 44.29; memory java change mb -1.22; memory native mb 317; memory native change mb 0.735; screen frames 21; screen dropped frames 2; screen longest frame ms 33.34
- **Remark:** Tried on a 512 x 341 photo

#### EXP-03: Save as PNG

- **Status:** Warning, 3065 ms
- **Area:** Saving and export
- **Started:** 2026-12-28 16:12:20
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format PNG; quality 100; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as PNG 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** PNG: 4.6 MB in 2720 ms, decoded in 133 ms, 99.0 dB
- **Timings:** encode 2720 ms; decode 133 ms
- **Measured:** bytes 4810464; megabytes 4.59; encode ms 2720; decode ms 133; psnr db 99; memory java mb 59.80; memory java change mb 15.48; memory native mb 316; memory native change mb -0.706; screen frames 181; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** Saving took 2720 ms (aim under 1500 ms)
- **Remark:** Tried on a 512 x 341 photo

#### EXP-04: Save as WEBP lossless

- **Status:** Warning, 3719 ms
- **Area:** Saving and export
- **Started:** 2026-12-28 16:12:23
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format WEBP lossless; quality 100; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as WEBP lossless 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** WEBP lossless: 3.8 MB in 3359 ms, decoded in 175 ms, 99.0 dB
- **Timings:** encode 3359 ms; decode 175 ms
- **Measured:** bytes 3963736; megabytes 3.78; encode ms 3359; decode ms 175; psnr db 99; memory java mb 51.57; memory java change mb -8.26; memory native mb 316; memory native change mb -0.015; screen frames 224; screen dropped frames 0; screen longest frame ms 16.67
- **Problem:** Saving took 3359 ms (aim under 1500 ms)
- **Remark:** Tried on a 512 x 341 photo

#### EXP-05: Save as WEBP 90

- **Status:** Pass, 1263 ms
- **Area:** Saving and export
- **Started:** 2026-12-28 16:12:27
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format WEBP 90; quality 90; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as WEBP 90 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** WEBP 90: 0.3 MB in 962 ms, decoded in 89 ms, 44.6 dB
- **Timings:** encode 962 ms; decode 89 ms
- **Measured:** bytes 307704; megabytes 0.293; encode ms 962; decode ms 89; psnr db 44.64; memory java mb 59.40; memory java change mb 7.79; memory native mb 317; memory native change mb 0.729; screen frames 75; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Tried on a 512 x 341 photo

### Engine and speed

#### ENG-01: Editor runs on the graphics chip

- **Status:** Pass, 673 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:12:28
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Start the develop engine 2. Run its own check of the GPU against the CPU reference
- **Expected:** The editor runs on the GPU and matches the reference
- **Actual:** GPU (Android Emulator OpenGL ES Translator (Google SwiftShader) / OpenGL ES 3.0 (OpenGL ES 3.0 SwiftShader 4.0.0.1)); matches the reference at 91.9 dB
- **Measured:** gpu 1; reference psnr db 91.88; memory java mb 44.87; memory java change mb -14.59; memory native mb 316; memory native change mb -0.714; screen frames 12; screen dropped frames 2; screen longest frame ms 33.33
- **Pictures:** images/ENG-01_engine_reference.png (430 x 160 px, 30 KB)

#### ENG-02: Full-size develop speed

- **Status:** Warning, 5490 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:12:29
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** size 4000 x 3000
- **Steps:** 1. Develop a 12 MP picture with a typical edit at full size 2. Time it and note the memory used
- **Expected:** Under 2.5 s for 12 MP; no out-of-memory
- **Actual:** 12 MP develop: 3075 ms
- **Timings:** develop 12mp 3075 ms
- **Measured:** ms 3075; target ms 2500; limit ms 5000; memory growth mb 45.39; memory java mb 35.72; memory java change mb -9.19; memory native mb 364; memory native change mb 48.05; screen frames 323; screen dropped frames 2; screen longest frame ms 33.33
- **Problem:** 3075 ms; aim under 2500 ms
- **Remark:** Memory grew by 45 MB

#### ENG-03: Same edit, same result

- **Status:** Pass, 503 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:12:34
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Render the same edit twice 2. Compare the two results pixel by pixel
- **Expected:** Both results are identical (or within 1 level)
- **Actual:** The two renders differ by at most 0 levels
- **Measured:** max difference 0; memory java mb 52.70; memory java change mb 16.88; memory native mb 316; memory native change mb 0.029; screen frames 28; screen dropped frames 0; screen longest frame ms 16.67

#### ENG-04: Memory stays steady

- **Status:** Pass, 33323 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:12:35
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Note the memory used 2. Render 20 edits in a row 3. Note the memory again
- **Expected:** Memory grows by less than 64 MB over 20 edits (no leak)
- **Actual:** Memory grew by 13 MB over 20 edits
- **Measured:** memory growth mb 13.35; memory java mb 37.13; memory java change mb -15.60; memory native mb 316; memory native change mb 0.006; screen frames 1983; screen dropped frames 15; screen longest frame ms 117

#### ENG-05: Slider preview speed

- **Status:** Fail, 34215 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:08
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Render 30 slider changes at preview size (about 1.5 MP) 2. Time each one
- **Expected:** Under 120 ms each on average
- **Actual:** Slider preview render: 496 ms
- **Timings:** first 530 ms; slowest 586 ms
- **Measured:** ms 496; target ms 120; limit ms 400; average ms 496; slowest ms 586; renders 30; memory java mb 94.20; memory java change mb 57.01; memory native mb 322; memory native change mb 6.24; screen frames 2051; screen dropped frames 5; screen longest frame ms 33.33
- **Problem:** 496 ms is over the 400 ms limit

#### ORI-01: Photo saved the right way up: phone upright

- **Status:** Pass, 2 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 0
- **Steps:** 1. Feed the gravity reading of a phone held upright (0°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 0°
- **Actual:** Phone upright: every pose saves the photo at 0°
- **Measured:** poses 12; memory java mb 94.27; memory java change mb 0.033; memory native mb 322; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-02: Photo saved the right way up: phone turned right

- **Status:** Pass, 1 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 90
- **Steps:** 1. Feed the gravity reading of a phone held turned right (90°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 90°
- **Actual:** Phone turned right: every pose saves the photo at 90°
- **Measured:** poses 12; memory java mb 94.34; memory java change mb 0.037; memory native mb 322; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-03: Photo saved the right way up: phone upside down

- **Status:** Pass, 3 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 180
- **Steps:** 1. Feed the gravity reading of a phone held upside down (180°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 180°
- **Actual:** Phone upside down: every pose saves the photo at 180°
- **Measured:** poses 12; memory java mb 94.41; memory java change mb 0.033; memory native mb 322; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-04: Photo saved the right way up: phone turned left

- **Status:** Pass, 15 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** quarter 270
- **Steps:** 1. Feed the gravity reading of a phone held turned left (270°), leaning and twisted a little 2. Start from each of the other three ways 3. Read the rotation the photo would be saved with
- **Expected:** Every pose saves the photo at 270°
- **Actual:** Phone turned left: every pose saves the photo at 270°
- **Measured:** poses 12; memory java mb 94.54; memory java change mb 0.098; memory native mb 322; memory native change mb 0.058; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** 12 poses from the 3 other quarters

#### ORI-05: Pointing at the floor keeps the photo's rotation

- **Status:** Pass, 92 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Hold the phone each of the four ways 2. Point it at the floor or the ceiling, twisted any way 3. Read the rotation the photo would be saved with
- **Expected:** The rotation stays the way the phone was last held, as on Samsung's camera
- **Actual:** Pointed at the floor or ceiling, the photo keeps the way the phone was last held
- **Measured:** poses 288; memory java mb 94.74; memory java change mb 0.168; memory native mb 322; memory native change mb 0.012; screen frames 2; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** 288 poses

#### MOT-01: Motion photo video can be played and its frame picked

- **Status:** Pass, 41 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Save a photo with a short video in the Motion Photo format 2. Find the video again as the gallery does 3. Compare it byte by byte and read the key-frame time
- **Expected:** The same video and key-frame time come back
- **Actual:** A motion photo's video and key-frame time are found again after saving
- **Timings:** write and read 1 ms
- **Measured:** memory java mb 94.91; memory java change mb 0.176; memory native mb 323; memory native change mb 0.304; screen frames 1; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Google Motion Photo format 1

#### SET-01: Settings search finds the right rows

- **Status:** Pass, 21 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Search for motion, HDR video, noise minimal and sound 2. Compare with the rows each should find
- **Expected:** Each search finds its rows and nothing else
- **Actual:** Settings search finds rows by title, summary, group and choices
- **Measured:** memory java mb 95.05; memory java change mb 0.102; memory native mb 323; memory native change mb 0.010; screen frames 1; screen dropped frames 0; screen longest frame ms 0

#### TRK-01: Tracking box follows a subject moving slow (a fifth of the frame a second)

- **Status:** Pass, 576 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:42
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** speed 0.6% of the width a frame
- **Steps:** 1. Start tracking a textured subject on a textured background at the tracker's size (160 px) 2. Move it along a curving path for 90 frames (3 s at 30 fps) 3. Time each update and measure how far the box is from the subject
- **Expected:** Every update under 8 ms, box centre within 35% of the subject on average, never lost
- **Actual:** Slow: box within 7% of the subject on average (worst 32%), 3.3 ms per update (slowest 5%: 3.7 ms)
- **Measured:** update ms median 3.32; update ms p95 3.69; error box mean 0.069; error box max 0.325; speed width per s 0.180; frames 90; memory java mb 91.28; memory java change mb -3.81; memory native mb 316; memory native change mb -6.28; screen frames 35; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** The screen asks for one update per preview frame (33 ms) and the box glides between updates
- **Remark:** Budget left for the frame copy: 29 ms

#### TRK-02: Tracking box follows a subject moving walking pace (more than half the frame a second)

- **Status:** Pass, 446 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:43
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** speed 2.0% of the width a frame
- **Steps:** 1. Start tracking a textured subject on a textured background at the tracker's size (160 px) 2. Move it along a curving path for 90 frames (3 s at 30 fps) 3. Time each update and measure how far the box is from the subject
- **Expected:** Every update under 8 ms, box centre within 35% of the subject on average, never lost
- **Actual:** Walking pace: box within 9% of the subject on average (worst 61%), 3.2 ms per update (slowest 5%: 6.2 ms)
- **Measured:** update ms median 3.19; update ms p95 6.21; error box mean 0.088; error box max 0.612; speed width per s 0.600; frames 90; memory java mb 43.21; memory java change mb -48.10; memory native mb 316; memory native change mb -0.011; screen frames 26; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** The screen asks for one update per preview frame (33 ms) and the box glides between updates
- **Remark:** Budget left for the frame copy: 27 ms

#### TRK-03: Tracking box follows a subject moving fast (more than the whole frame a second)

- **Status:** Pass, 426 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:43
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** speed 4.0% of the width a frame
- **Steps:** 1. Start tracking a textured subject on a textured background at the tracker's size (160 px) 2. Move it along a curving path for 90 frames (3 s at 30 fps) 3. Time each update and measure how far the box is from the subject
- **Expected:** Every update under 8 ms, box centre within 35% of the subject on average, never lost
- **Actual:** Fast: box within 9% of the subject on average (worst 62%), 3.0 ms per update (slowest 5%: 3.4 ms)
- **Measured:** update ms median 2.99; update ms p95 3.40; error box mean 0.092; error box max 0.618; speed width per s 1.20; frames 90; memory java mb 59.59; memory java change mb 16.35; memory native mb 316; memory native change mb 0.010; screen frames 24; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** The screen asks for one update per preview frame (33 ms) and the box glides between updates
- **Remark:** Budget left for the frame copy: 30 ms

#### TRK-04: Tracking box holds still on a still subject

- **Status:** Pass, 359 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:44
- **Kind:** User experience; severity if it fails: P2 minor
- **Steps:** 1. Track a subject that does not move for 90 frames 2. Measure how far the box wanders
- **Expected:** The box moves less than 6% of its size
- **Actual:** Still subject: box moved at most 0.0% of its size over 90 frames
- **Measured:** jitter box max 0; update ms median 2.89; memory java mb 48.40; memory java change mb -11.22; memory native mb 316; memory native change mb 0.012; screen frames 18; screen dropped frames 3; screen longest frame ms 66.67

#### SCN-01: Scene suggestions are right on photos with a clear scene

- **Status:** Pass, 1390 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:44
- **Kind:** Image quality; severity if it fails: P1 major
- **Steps:** 1. Run the camera's scene labeller on a dog, a cat, two dishes, four landscapes and a town hall 2. Judge each with the camera's rules 3. List every label it saw
- **Expected:** At least 8 of 10 photos get the right suggestion
- **Actual:** Right scene found on 9 of 9 sample photos
- **Measured:** pictures 9; right 9; share right 1; label ms median 30; memory java mb 50.25; memory java change mb 1.85; memory native mb 327; memory native change mb 10.35; screen frames 82; screen dropped frames 2; screen longest frame ms 50.00
- **Remark:** dog (dog): Pet; label 98%; labels: Dog 99%, Pet 96%
- **Remark:** food (food): Food; label 96%; labels: Pizza 97%, Food 96%, Cuisine 90%, Fast food 83%, Bread 78%
- **Remark:** dessert (dessert): Food; label 95%; labels: Food 95%, Cuisine 88%, Vegetable 61%, Tableware 60%, Meal 60%
- **Remark:** lake (lake): Sunset; label 91%; labels: Sky 94%, Sunset 92%, Lake 88%, Rock 83%, River 78%
- **Remark:** mountain_peak (mountain peak): Landscape; label 96%; labels: Mountain 96%, Sunset 93%, Sky 93%, Rock 87%
- **Remark:** valley (valley): Landscape; label 96%; labels: Mountain 96%, Forest 85%, Sky 85%, Jungle 84%, Prairie 74%
- **Remark:** coast (coast): Snow or beach; label 80%; labels: Rock 87%, Beach 80%, Branch 78%, Bird 66%, Vacation 65%
- **Remark:** town_hall (town hall): Building; label 73%; labels: Crowd 89%, Road 73%, Building 73%, Tower 73%, Leisure 67%
- **Remark:** cat (cat close up): Pet; label 99%; labels: Cat 100%, Pet 97%, Ear 80%, Textile 75%, Eyelash 73%

#### SCN-02: No false suggestions on ordinary scenes

- **Status:** Pass, 1 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:46
- **Kind:** Image quality; severity if it fails: P1 major
- **Steps:** 1. Run the labeller on floor tiles with a comb, patterned tiles, a wall, wood, jeans cloth and concrete 2. And on a car, a motorbike, a statue, a cactus, an astronaut and a coffee 3. Judge each with the camera's rules
- **Expected:** No pet, food or stage suggestion on any of them
- **Actual:** No suggestion on 12 of 12 ordinary scenes (0 false suggestions)
- **Measured:** pictures 12; right 12; share right 1; label ms median 27; memory java mb 50.31; memory java change mb 0.033; memory native mb 327; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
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

- **Status:** Pass, 2 ms
- **Area:** Engine and speed
- **Started:** 2026-12-28 16:13:46
- **Kind:** User experience; severity if it fails: P2 minor
- **Steps:** 1. Offer pet and food for one or two samples at a time 2. Offer a steady food scene
- **Expected:** Flashes show nothing; a steady scene shows within about 2 s
- **Actual:** Flashes never show; a steady scene shows after 3 samples (1.4 s)
- **Measured:** show after ms 1400; memory java mb 50.41; memory java change mb 0.033; memory native mb 327; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** Sampled every 0.7 s; three of the last four samples must agree

### User experience

#### UX-CAM-OPEN: Camera opens quickly

- **Status:** Pass, 1668 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:46
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Camera; check opens quickly
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 651 ms
- **Timings:** open 651 ms
- **Measured:** elements 28; tap targets 20; open ms 651; memory java mb 69.01; memory java change mb 18.57; memory native mb 329; memory native change mb 1.83; screen frames 42; screen dropped frames 57; screen longest frame ms 217

#### UX-CAM-TAP: Camera tap targets are big enough

- **Status:** Pass, 1049 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:47
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Camera; check tap targets are big enough
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 20 tap targets, 0 under 48 dp
- **Timings:** open 351 ms
- **Measured:** elements 28; tap targets 20; partly scrolled targets 6; small targets 0; smallest target dp 48; shutter x share 0.500; shutter y share 0.832; entry gallery 1; entry settings 1; entry switch camera 1; entry modes 1; entry looks 1; entry presets 1; memory java mb 59.42; memory java change mb -9.63; memory native mb 317; memory native change mb -11.20; screen frames 36; screen dropped frames 28; screen longest frame ms 200
- **Remark:** 6 tap targets were partly scrolled out of view and not measured

#### UX-CAM-NAME: Camera every control has a name

- **Status:** Pass, 1341 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:48
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check every control has a name
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 20 of 20 tap targets have a name
- **Timings:** open 388 ms
- **Measured:** elements 28; tap targets 20; unnamed targets 0; memory java mb 56.47; memory java change mb -2.98; memory native mb 317; memory native change mb 0.201; screen frames 35; screen dropped frames 43; screen longest frame ms 200

#### UX-CAM-TEXT: Camera text fits

- **Status:** Pass, 938 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:50
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check text fits
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 8 texts, 0 cut off
- **Timings:** open 333 ms
- **Measured:** elements 28; tap targets 20; texts 8; cut texts 0; memory java mb 72.13; memory java change mb 15.53; memory native mb 316; memory native change mb 0.089; screen frames 24; screen dropped frames 28; screen longest frame ms 183

#### UX-CAM-SIZE: Camera text is readable

- **Status:** Pass, 1361 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:51
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Camera; check text is readable
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 8 texts measured, 0 under 11 sp
- **Timings:** open 467 ms
- **Measured:** elements 28; tap targets 20; smallest text sp 12; tiny texts 0; memory java mb 58.93; memory java change mb -13.27; memory native mb 316; memory native change mb -0.072; screen frames 38; screen dropped frames 40; screen longest frame ms 267

#### UX-CAM-CONTRAST: Camera text has enough contrast

- **Status:** Pass, 831 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:52
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check text has enough contrast
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 8 texts sampled, 0 below the contrast they need
- **Timings:** open 290 ms
- **Measured:** elements 28; tap targets 20; lowest contrast 5.96; low contrast texts 0; memory java mb 75.44; memory java change mb 16.47; memory native mb 316; memory native change mb 0.093; screen frames 27; screen dropped frames 21; screen longest frame ms 167
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-CAM-BOUNDS: Camera nothing is off screen

- **Status:** Pass, 1172 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:53
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check nothing is off screen
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 2 under a system bar
- **Timings:** open 453 ms
- **Measured:** elements 28; tap targets 20; off screen 0; under system bars 2; memory java mb 67.02; memory java change mb 16.38; memory native mb 317; memory native change mb 0.210; screen frames 38; screen dropped frames 32; screen longest frame ms 283
- **Remark:** "Camera settings" reaches under a system bar
- **Remark:** "Show looks" reaches under a system bar

#### UX-CAM-OVERLAP: Camera controls do not overlap

- **Status:** Pass, 1108 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:54
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Camera; check controls do not overlap
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 306 ms
- **Measured:** elements 28; tap targets 20; overlapping pairs 0; memory java mb 60.07; memory java change mb -6.98; memory native mb 317; memory native change mb -0.063; screen frames 29; screen dropped frames 36; screen longest frame ms 200

#### UX-SET-OPEN: Settings opens quickly

- **Status:** Warning, 1607 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:55
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Settings; check opens quickly
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 1128 ms
- **Timings:** open 1128 ms
- **Measured:** elements 34; tap targets 13; open ms 1128; memory java mb 60.86; memory java change mb 0.721; memory native mb 317; memory native change mb 0.208; screen frames 33; screen dropped frames 64; screen longest frame ms 683
- **Problem:** Took 1128 ms to open (aim under 800 ms)

#### UX-SET-TAP: Settings tap targets are big enough

- **Status:** Warning, 674 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:57
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Settings; check tap targets are big enough
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 13 tap targets, 1 under 48 dp
- **Timings:** open 195 ms
- **Measured:** elements 34; tap targets 13; partly scrolled targets 1; small targets 1; smallest target dp 17.90; memory java mb 59.25; memory java change mb -1.63; memory native mb 316; memory native change mb -0.482; screen frames 39; screen dropped frames 2; screen longest frame ms 33.33
- **Problem:** "Search settings" is 277 x 18 dp
- **Remark:** 1 tap targets were partly scrolled out of view and not measured

#### UX-SET-NAME: Settings every control has a name

- **Status:** Pass, 685 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:58
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check every control has a name
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 13 of 13 tap targets have a name
- **Timings:** open 196 ms
- **Measured:** elements 34; tap targets 13; unnamed targets 0; memory java mb 76.10; memory java change mb 16.82; memory native mb 316; memory native change mb 0.001; screen frames 40; screen dropped frames 1; screen longest frame ms 33.33

#### UX-SET-TEXT: Settings text fits

- **Status:** Pass, 708 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:58
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check text fits
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 21 texts, 0 cut off
- **Timings:** open 199 ms
- **Measured:** elements 34; tap targets 13; texts 21; cut texts 0; memory java mb 61.69; memory java change mb 11.15; memory native mb 316; memory native change mb -0.002; screen frames 43; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SET-SIZE: Settings text is readable

- **Status:** Pass, 690 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:13:59
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Settings; check text is readable
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 21 texts measured, 0 under 11 sp
- **Timings:** open 195 ms
- **Measured:** elements 34; tap targets 13; smallest text sp 13; tiny texts 0; memory java mb 66.95; memory java change mb 5.22; memory native mb 316; memory native change mb 0.001; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SET-CONTRAST: Settings text has enough contrast

- **Status:** Pass, 523 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:00
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check text has enough contrast
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 21 texts sampled, 0 below the contrast they need
- **Timings:** open 39 ms
- **Measured:** elements 34; tap targets 13; lowest contrast 7.35; low contrast texts 0; memory java mb 71.20; memory java change mb 4.22; memory native mb 316; memory native change mb 0.007; screen frames 30; screen dropped frames 1; screen longest frame ms 33.33
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-SET-BOUNDS: Settings nothing is off screen

- **Status:** Pass, 685 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:00
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check nothing is off screen
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 190 ms
- **Measured:** elements 34; tap targets 13; off screen 0; under system bars 0; memory java mb 74.48; memory java change mb 3.25; memory native mb 316; memory native change mb -0.000; screen frames 41; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SET-OVERLAP: Settings controls do not overlap

- **Status:** Pass, 520 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:01
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Settings; check controls do not overlap
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 34 ms
- **Measured:** elements 34; tap targets 13; overlapping pairs 0; memory java mb 54.32; memory java change mb -20.20; memory native mb 316; memory native change mb 0.009; screen frames 31; screen dropped frames 0; screen longest frame ms 16.67

#### UX-EDI-OPEN: Editor opens quickly

- **Status:** Fail, 7609 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:02
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Editor; check opens quickly
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 7025 ms
- **Timings:** open 7025 ms
- **Measured:** elements 49; tap targets 24; open ms 7025; memory java mb 84.35; memory java change mb 30.00; memory native mb 327; memory native change mb 11.28; screen frames 25; screen dropped frames 432; screen longest frame ms 6400
- **Problem:** Took 7025 ms to open (over 2000 ms)

#### UX-EDI-TAP: Editor tap targets are big enough

- **Status:** Pass, 543 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:09
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Editor; check tap targets are big enough
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 24 tap targets, 0 under 48 dp
- **Timings:** open 73 ms
- **Measured:** elements 49; tap targets 24; partly scrolled targets 1; small targets 0; smallest target dp 48; memory java mb 114; memory java change mb 28.48; memory native mb 325; memory native change mb -2.89; screen frames 26; screen dropped frames 7; screen longest frame ms 99.99
- **Remark:** 1 tap targets were partly scrolled out of view and not measured

#### UX-EDI-NAME: Editor every control has a name

- **Status:** Pass, 1220 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:10
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check every control has a name
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 26 of 26 tap targets have a name
- **Timings:** open 808 ms
- **Measured:** elements 51; tap targets 26; unnamed targets 0; memory java mb 86.06; memory java change mb -29.33; memory native mb 328; memory native change mb 3.18; screen frames 49; screen dropped frames 24; screen longest frame ms 333

#### UX-EDI-TEXT: Editor text fits

- **Status:** Pass, 614 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:11
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check text fits
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 25 texts, 0 cut off
- **Timings:** open 224 ms
- **Measured:** elements 49; tap targets 24; texts 25; cut texts 0; memory java mb 105; memory java change mb 18.83; memory native mb 328; memory native change mb 0.022; screen frames 34; screen dropped frames 3; screen longest frame ms 50.00

#### UX-EDI-SIZE: Editor text is readable

- **Status:** Pass, 508 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:12
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Editor; check text is readable
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 25 texts measured, 0 under 11 sp
- **Timings:** open 54 ms
- **Measured:** elements 49; tap targets 24; smallest text sp 11; tiny texts 0; memory java mb 99.90; memory java change mb 14.76; memory native mb 328; memory native change mb 0.025; screen frames 27; screen dropped frames 3; screen longest frame ms 50.00

#### UX-EDI-CONTRAST: Editor text has enough contrast

- **Status:** Warning, 678 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:12
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check text has enough contrast
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 25 texts sampled, 22 below the contrast they need
- **Timings:** open 206 ms
- **Measured:** elements 49; tap targets 24; lowest contrast 1.42; low contrast texts 22; memory java mb 109; memory java change mb 9.53; memory native mb 330; memory native change mb 2.13; screen frames 28; screen dropped frames 13; screen longest frame ms 83.33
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

- **Status:** Pass, 619 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:13
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check nothing is off screen
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 40 ms
- **Measured:** elements 49; tap targets 24; off screen 0; under system bars 0; memory java mb 105; memory java change mb -5.63; memory native mb 329; memory native change mb -1.09; screen frames 33; screen dropped frames 3; screen longest frame ms 66.67

#### UX-EDI-OVERLAP: Editor controls do not overlap

- **Status:** Pass, 703 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:13
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Editor; check controls do not overlap
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 214 ms
- **Measured:** elements 49; tap targets 24; overlapping pairs 0; memory java mb 102; memory java change mb -3.62; memory native mb 329; memory native change mb 0.018; screen frames 34; screen dropped frames 10; screen longest frame ms 150

#### UX-GAL-OPEN: Gallery opens quickly

- **Status:** Pass, 1211 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:14
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Gallery; check opens quickly
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 737 ms
- **Timings:** open 737 ms
- **Measured:** elements 21; tap targets 14; open ms 737; memory java mb 103; memory java change mb 1.07; memory native mb 336; memory native change mb 7.24; screen frames 34; screen dropped frames 35; screen longest frame ms 183

#### UX-GAL-TAP: Gallery tap targets are big enough

- **Status:** Pass, 463 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:15
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Gallery; check tap targets are big enough
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 14 tap targets, 0 under 48 dp
- **Timings:** open 25 ms
- **Measured:** elements 21; tap targets 14; partly scrolled targets 0; small targets 0; smallest target dp 48; edit button 0; memory java mb 63.41; memory java change mb -39.31; memory native mb 336; memory native change mb -0.011; screen frames 25; screen dropped frames 1; screen longest frame ms 33.33

#### UX-GAL-NAME: Gallery every control has a name

- **Status:** Pass, 467 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:16
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check every control has a name
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 14 of 14 tap targets have a name
- **Timings:** open 23 ms
- **Measured:** elements 21; tap targets 14; unnamed targets 0; memory java mb 70.03; memory java change mb 6.59; memory native mb 335; memory native change mb -1.03; screen frames 27; screen dropped frames 1; screen longest frame ms 33.33

#### UX-GAL-TEXT: Gallery text fits

- **Status:** Pass, 616 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:16
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check text fits
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 7 texts, 0 cut off
- **Timings:** open 187 ms
- **Measured:** elements 21; tap targets 14; texts 7; cut texts 0; memory java mb 79.43; memory java change mb 9.36; memory native mb 335; memory native change mb -0.003; screen frames 35; screen dropped frames 2; screen longest frame ms 33.33

#### UX-GAL-SIZE: Gallery text is readable

- **Status:** Pass, 609 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:17
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Gallery; check text is readable
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 7 texts measured, 0 under 11 sp
- **Timings:** open 172 ms
- **Measured:** elements 21; tap targets 14; smallest text sp 12; tiny texts 0; memory java mb 65.97; memory java change mb -13.49; memory native mb 335; memory native change mb 0.002; screen frames 37; screen dropped frames 0; screen longest frame ms 16.67

#### UX-GAL-CONTRAST: Gallery text has enough contrast

- **Status:** Pass, 631 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:17
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check text has enough contrast
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 7 texts sampled, 0 below the contrast they need
- **Timings:** open 175 ms
- **Measured:** elements 21; tap targets 14; lowest contrast 8.59; low contrast texts 0; memory java mb 76.62; memory java change mb 10.62; memory native mb 335; memory native change mb -0.014; screen frames 37; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-GAL-BOUNDS: Gallery nothing is off screen

- **Status:** Pass, 526 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:18
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check nothing is off screen
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 102 ms
- **Measured:** elements 21; tap targets 14; off screen 0; under system bars 0; memory java mb 65.54; memory java change mb -11.12; memory native mb 335; memory native change mb 0.016; screen frames 28; screen dropped frames 3; screen longest frame ms 50.00

#### UX-GAL-OVERLAP: Gallery controls do not overlap

- **Status:** Warning, 455 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:19
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Gallery; check controls do not overlap
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 2 pairs of overlapping tap targets
- **Timings:** open 20 ms
- **Measured:** elements 21; tap targets 14; overlapping pairs 2; memory java mb 62.11; memory java change mb -3.46; memory native mb 335; memory native change mb 0.007; screen frames 25; screen dropped frames 1; screen longest frame ms 33.33
- **Problem:** "Lumora" overlaps "Self-test 439 of 472 · UX-GAL-OVERLAP"
- **Problem:** "All photos" overlaps "Self-test 439 of 472 · UX-GAL-OVERLAP"

#### UX-SEL-OPEN: Self-test opens quickly

- **Status:** Pass, 744 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:19
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Self-test; check opens quickly
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 121 ms
- **Timings:** open 121 ms
- **Measured:** elements 63; tap targets 21; open ms 121; memory java mb 66.50; memory java change mb 4.33; memory native mb 336; memory native change mb 0.490; screen frames 42; screen dropped frames 4; screen longest frame ms 66.67

#### UX-SEL-TAP: Self-test tap targets are big enough

- **Status:** Warning, 823 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:20
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Self-test; check tap targets are big enough
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 21 tap targets, 1 under 48 dp
- **Timings:** open 209 ms
- **Measured:** elements 63; tap targets 21; partly scrolled targets 2; small targets 1; smallest target dp 44.19; memory java mb 84.22; memory java change mb 17.65; memory native mb 335; memory native change mb -0.395; screen frames 47; screen dropped frames 2; screen longest frame ms 50.00
- **Problem:** "All" is 44 x 48 dp
- **Remark:** 2 tap targets were partly scrolled out of view and not measured

#### UX-SEL-NAME: Self-test every control has a name

- **Status:** Pass, 720 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:21
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check every control has a name
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 21 of 21 tap targets have a name
- **Timings:** open 70 ms
- **Measured:** elements 62; tap targets 21; unnamed targets 0; memory java mb 66.77; memory java change mb -17.49; memory native mb 335; memory native change mb -0.015; screen frames 41; screen dropped frames 3; screen longest frame ms 33.33

#### UX-SEL-TEXT: Self-test text fits

- **Status:** Pass, 834 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:21
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check text fits
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 42 texts, 0 cut off
- **Timings:** open 206 ms
- **Measured:** elements 63; tap targets 21; texts 42; cut texts 0; memory java mb 65.92; memory java change mb -0.881; memory native mb 335; memory native change mb 0.000; screen frames 50; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SEL-SIZE: Self-test text is readable

- **Status:** Pass, 825 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:22
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Self-test; check text is readable
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 42 texts measured, 0 under 11 sp
- **Timings:** open 215 ms
- **Measured:** elements 63; tap targets 21; smallest text sp 13; tiny texts 0; memory java mb 74.77; memory java change mb 8.81; memory native mb 335; memory native change mb 0.006; screen frames 50; screen dropped frames 0; screen longest frame ms 16.67

#### UX-SEL-CONTRAST: Self-test text has enough contrast

- **Status:** Pass, 839 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:23
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check text has enough contrast
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 41 texts sampled, 0 below the contrast they need
- **Timings:** open 203 ms
- **Measured:** elements 62; tap targets 21; lowest contrast 5.99; low contrast texts 0; memory java mb 80.32; memory java change mb 5.53; memory native mb 335; memory native change mb 0.002; screen frames 50; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-SEL-BOUNDS: Self-test nothing is off screen

- **Status:** Pass, 701 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:24
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check nothing is off screen
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 1 under a system bar
- **Timings:** open 53 ms
- **Measured:** elements 63; tap targets 21; off screen 0; under system bars 1; memory java mb 65.16; memory java change mb -15.20; memory native mb 335; memory native change mb 0.014; screen frames 42; screen dropped frames 0; screen longest frame ms 16.67
- **Remark:** "CAM-ZOOM-02 Photo at 1x, Fail" reaches under a system bar

#### UX-SEL-OVERLAP: Self-test controls do not overlap

- **Status:** Pass, 676 ms
- **Area:** User experience
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Self-test; check controls do not overlap
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 58 ms
- **Measured:** elements 62; tap targets 21; overlapping pairs 0; memory java mb 82.11; memory java change mb 16.92; memory native mb 335; memory native change mb 0.005; screen frames 37; screen dropped frames 2; screen longest frame ms 50.00

### Usability

#### USE-01: Shutter is in easy thumb reach

- **Status:** Pass, 0 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: the shutter's centre is in the lower third of the screen and within the middle 60% of its width
- **Expected:** The shutter's centre is in the lower third of the screen and within the middle 60% of its width
- **Actual:** Shutter centre at 50% across and 83% down
- **Measured:** shutter x share 0.500; shutter y share 0.832; memory java mb 82.14; memory java change mb 0; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-02: Main actions are one tap from the camera

- **Status:** Pass, 0 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: gallery, mode switch, lens switch, flash, settings and preset strip are all visible on the camera screen without opening anything
- **Expected:** Gallery, mode switch, lens switch, flash, settings and preset strip are all visible on the camera screen without opening anything
- **Actual:** 6 of 6 main actions are on the camera screen
- **Measured:** entry gallery 1; entry settings 1; entry switch camera 1; entry modes 1; entry looks 1; entry presets 1; memory java mb 82.21; memory java change mb 0.033; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-03: Shutter to saved photo is quick

- **Status:** Fail, 1 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P1 major
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: in Photo mode at 1x a photo is saved in under 1.5 s on average; over 3 s fails
- **Expected:** In Photo mode at 1x a photo is saved in under 1.5 s on average; over 3 s fails
- **Actual:** Shutter to saved, Photo 1x: 14426 ms
- **Measured:** ms 14426; target ms 1500; limit ms 3000; memory java mb 82.24; memory java change mb 0; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** 14426 ms is over the 3000 ms limit

#### USE-04: Switching camera mode is quick

- **Status:** Pass, 1 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: each mode switch is ready to shoot in under 1.2 s on average; over 2.5 s fails
- **Expected:** Each mode switch is ready to shoot in under 1.2 s on average; over 2.5 s fails
- **Actual:** Average mode switch: 255 ms (target 1200 ms)
- **Measured:** ms 255; target ms 1200; limit ms 2500; memory java mb 82.31; memory java change mb 0.033; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-05: Zoom steps respond at once

- **Status:** Pass, 2 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: each zoom step is applied in under 400 ms; over 1 s fails
- **Expected:** Each zoom step is applied in under 400 ms; over 1 s fails
- **Actual:** Slowest zoom step: 1 ms (target 400 ms)
- **Measured:** ms 1; target ms 400; limit ms 1000; memory java mb 82.37; memory java change mb 0.033; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-06: Editor opens quickly

- **Status:** Fail, 2 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: a 12 MP photo opens in the editor, ready to edit, in under 1.5 s
- **Expected:** A 12 MP photo opens in the editor, ready to edit, in under 1.5 s
- **Actual:** Editor open: 7025 ms
- **Measured:** ms 7025; target ms 1500; limit ms 3000; memory java mb 82.40; memory java change mb 0; memory native mb 335; memory native change mb -0.003; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** 7025 ms is over the 3000 ms limit

#### USE-07: Editor sliders feel live

- **Status:** Fail, 3 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: a slider change renders the preview-size picture in under 120 ms on average
- **Expected:** A slider change renders the preview-size picture in under 120 ms on average
- **Actual:** Average slider render: 496 ms
- **Measured:** ms 496; target ms 120; limit ms 400; memory java mb 82.00; memory java change mb -0.467; memory native mb 335; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** 496 ms is over the 400 ms limit

#### USE-08: Every capture gives feedback

- **Status:** Pass, 2 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P1 major
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: every photo case reported a saved photo or a clear error; none was silent
- **Expected:** Every photo case reported a saved photo or a clear error; none was silent
- **Actual:** 11 of 11 captures ended with a saved file or a clear error
- **Measured:** silent 0; memory java mb 62.46; memory java change mb 0.033; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### USE-09: Few steps from shot to edit

- **Status:** Warning, 1 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P3 cosmetic
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: from the camera, the last photo opens in the editor in 2 taps or fewer (thumbnail, then Edit)
- **Expected:** From the camera, the last photo opens in the editor in 2 taps or fewer (thumbnail, then Edit)
- **Actual:** 3 taps from the camera to the editor
- **Measured:** taps 3; memory java mb 62.53; memory java change mb 0.033; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** Takes 3 taps; 2 is the aim

#### USE-10: Buttons follow one style

- **Status:** Warning, 1 ms
- **Area:** Usability
- **Started:** 2026-12-28 16:14:25
- **Kind:** Usability; severity if it fails: P3 cosmetic
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: every screen's tap targets are at least 48 dp, have a name, and none overlap (Style A, clean line)
- **Expected:** Every screen's tap targets are at least 48 dp, have a name, and none overlap (Style A, clean line)
- **Actual:** 12 of 15 screen checks on tap targets, names and overlaps passed
- **Measured:** checks with problems 3; memory java mb 62.60; memory java change mb 0.037; memory native mb 335; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Problem:** UX-SET-TAP: 13 tap targets, 1 under 48 dp
- **Problem:** UX-GAL-OVERLAP: 2 pairs of overlapping tap targets
- **Problem:** UX-SEL-TAP: 21 tap targets, 1 under 48 dp

### Restarts, interrupts and storage

#### ROB-SET-01: App settings survive a restart

- **Status:** Pass, 40 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:25
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store settings
- **Steps:** 1. Open a throwaway copy of the App settings store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** App settings: all 38 settings came back after a restart
- **Measured:** fields 38; lost 0; memory java mb 62.96; memory java change mb 0.328; memory native mb 335; memory native change mb 0.060; screen frames 2; screen dropped frames 0; screen longest frame ms 16.67

#### ROB-SET-02: Last preset, its edits and the mode survive a restart

- **Status:** Pass, 146 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:25
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store session
- **Steps:** 1. Open a throwaway copy of the Last preset, its edits and the mode store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Last preset, its edits and the mode: all 57 settings came back after a restart
- **Measured:** fields 57; lost 0; memory java mb 63.26; memory java change mb 0.270; memory native mb 335; memory native change mb 0.014; screen frames 7; screen dropped frames 2; screen longest frame ms 33.33

#### ROB-SET-03: Pro video and camera extras survive a restart

- **Status:** Pass, 47 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:26
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store pro_video
- **Steps:** 1. Open a throwaway copy of the Pro video and camera extras store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Pro video and camera extras: all 39 settings came back after a restart
- **Measured:** fields 39; lost 0; memory java mb 63.56; memory java change mb 0.262; memory native mb 335; memory native change mb 0.058; screen frames 2; screen dropped frames 0; screen longest frame ms 16.67

#### ROB-SET-04: Smart camera survive a restart

- **Status:** Pass, 98 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:26
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store smart_camera
- **Steps:** 1. Open a throwaway copy of the Smart camera store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Smart camera: all 3 settings came back after a restart
- **Measured:** fields 3; lost 0; memory java mb 63.79; memory java change mb 0.201; memory native mb 335; memory native change mb 0.001; screen frames 4; screen dropped frames 2; screen longest frame ms 50.00

#### ROB-SET-05: Battery care survive a restart

- **Status:** Pass, 127 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:26
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store care
- **Steps:** 1. Open a throwaway copy of the Battery care store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Battery care: all 7 settings came back after a restart
- **Measured:** fields 7; lost 0; memory java mb 64.03; memory java change mb 0.238; memory native mb 335; memory native change mb 0.010; screen frames 4; screen dropped frames 2; screen longest frame ms 50.00

#### ROB-SET-06: Your own presets survive a restart

- **Status:** Pass, 54 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:26
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** Store presets
- **Steps:** 1. Open a throwaway copy of the Your own presets store as the app does at start 2. Change every setting in it 3. Close it, as when the app is closed 4. Open it again and read every setting back
- **Expected:** Every setting reads back as it was changed
- **Actual:** Your own presets: all 55 settings came back after a restart
- **Measured:** fields 55; lost 0; memory java mb 64.33; memory java change mb 0.266; memory native mb 335; memory native change mb -0.035; screen frames 2; screen dropped frames 1; screen longest frame ms 33.33

#### ROB-SET-07: A damaged settings file doesn't stop the app

- **Status:** Pass, 133 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:26
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Write unreadable bytes into a throwaway copy of each settings file 2. Open it the way the app opens its own
- **Expected:** Each store opens with its defaults instead of failing
- **Actual:** All 6 settings files start fresh when damaged
- **Measured:** stores 6; memory java mb 64.73; memory java change mb 0.369; memory native mb 335; memory native change mb 0.007; screen frames 6; screen dropped frames 1; screen longest frame ms 33.33

#### ROB-INT-01: Camera taken away while the viewfinder runs

- **Status:** Pass, 11155 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:26
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** During while the viewfinder runs
- **Steps:** 1. Open the camera in Photo mode 2. Take the camera away, as a phone call or another app would 3. Give it back and time how long until it is ready 4. Take a photo
- **Expected:** The camera is back within 1.5 s, and the next photo saves
- **Actual:** Camera taken away while the viewfinder runs: back in 101 ms, next photo saved
- **Timings:** back 101 ms; after bind 0 ms; after zoom apply 0 ms; after shutter to frames 2321 ms; after shutter to saved 7310 ms
- **Measured:** back ms 101; after shutter to saved ms 7310; memory java mb 85.93; memory java change mb 21.17; memory native mb 336; memory native change mb 1.24; screen frames 419; screen dropped frames 251; screen longest frame ms 250
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/28 in 2316 ms (lag 2075 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 3920 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 2321 ms, finished in 4797 ms (look 4734 ms)
- **Full-size files:** ROB-INT-01_photo_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### ROB-INT-02: Camera taken away while a photo is saving

- **Status:** Pass, 12704 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:37
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** During while a photo is saving
- **Steps:** 1. Open the camera in Photo mode and press the shutter 2. Take the camera away, as a phone call or another app would 3. Give it back and time how long until it is ready 4. Take a photo
- **Expected:** The camera is back within 1.5 s, the photo is kept or the app says it was lost, and the next photo saves
- **Actual:** Camera taken away while a photo is saving: back in 118 ms, next photo saved
- **Timings:** shutter 2258 ms; photo ended 3384 ms; back 118 ms; after bind 0 ms; after zoom apply 2 ms; after shutter to frames 2022 ms; after shutter to saved 5877 ms
- **Measured:** back ms 118; after shutter to saved ms 5877; memory java mb 68.58; memory java change mb -17.42; memory native mb 336; memory native change mb -0.763; screen frames 490; screen dropped frames 272; screen longest frame ms 233
- **Remark:** The photo being saved was kept
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/29 in 2241 ms (lag 1952 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 843 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 2246 ms, finished in 1092 ms (look 1085 ms)
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/30 in 2004 ms (lag 1872 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 2642 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 2021 ms, finished in 3702 ms (look 3682 ms)
- **Full-size files:** ROB-INT-02_photo_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### ROB-INT-03: Camera taken away while a video records

- **Status:** Fail, 13266 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:14:50
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** During while a video records
- **Steps:** 1. Open the camera in Photo mode and start a video 2. Take the camera away, as a phone call or another app would 3. Give it back and time how long until it is ready 4. Take a photo
- **Expected:** The camera is back within 1.5 s, the clip so far is kept or the app says it was lost, and the next photo saves
- **Actual:** Camera taken away while a video records: back in 220 ms, next photo saved
- **Timings:** clip ended 690 ms; back 220 ms; after bind 0 ms; after zoom apply 0 ms; after shutter to frames 2293 ms; after shutter to saved 6958 ms
- **Measured:** back ms 220; after shutter to saved ms 6958; memory java mb 77.53; memory java change mb 8.92; memory native mb 337; memory native change mb 0.527; screen frames 346; screen dropped frames 426; screen longest frame ms 300
- **Problem:** What was in progress was lost and the app said nothing
- **Remark:** App log, error: [CameraEngine] Recording finalized with error 8 (no valid data) after 0.0 s, stopped by camera closed
- **Remark:** Stage, [CameraEngine] Saved content://media/external/images/media/31 in 2139 ms (lag 1876 ms)
- **Remark:** Stage, [CaptureFinisher] Finished 1280x960: noise=0.6 detail=0.29 skin=none chroma=0.5 faces=0 threads=1 in 3413 ms
- **Remark:** Stage, [CameraEngine] Photo JPEG: frames in 2293 ms, finished in 4484 ms (look 4475 ms)
- **Full-size files:** ROB-INT-03_photo_1.0x.jpg (960 x 1280 px, 225 KB, JPG)

#### ROB-STO-01: Free space on this phone

- **Status:** Pass, 6 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:15:03
- **Kind:** Functional; severity if it fails: P3 cosmetic
- **Steps:** 1. Read the free space and how many photos fit
- **Expected:** Over 500 MB free, so photos and videos can save
- **Actual:** 4.2 GB free, about 856 photos
- **Measured:** free gb 4.18; photos left 856; memory java mb 77.59; memory java change mb 0; memory native mb 337; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### ROB-STO-02: Low-space note on the viewfinder

- **Status:** Pass, 2 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:15:03
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Ask the viewfinder's note for 400 MB, 40 MB and no space, in photo and video
- **Expected:** A note shows at low and no space in photo and video, and none with plenty of space
- **Actual:** The free-space note shows at low space: 0.4 GB free · about 80 photos
- **Measured:** memory java mb 77.66; memory java change mb 0.037; memory native mb 337; memory native change mb 0.000; screen frames 0; screen dropped frames 0; screen longest frame ms 0

#### ROB-STO-03: Storage fills during a recording

- **Status:** Pass, 1 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:15:03
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Ask what the app says when a recording stops because storage is full, kept and lost
- **Expected:** The message says the storage is full and whether the clip was kept
- **Actual:** Storage full while recording says: "Recording stopped and saved: the storage is full."
- **Measured:** memory java mb 77.73; memory java change mb 0.033; memory native mb 337; memory native change mb 0; screen frames 0; screen dropped frames 0; screen longest frame ms 0
- **Remark:** If the clip is lost: "Recording not saved: the storage is full."

#### ROB-STO-04: Temporary files stay small

- **Status:** Pass, 29 ms
- **Area:** Restarts, interrupts and storage
- **Started:** 2026-12-28 16:15:03
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Measure the app's temporary files
- **Expected:** Under 500 MB of temporary files after the run's edits and exports
- **Actual:** 8 MB of temporary files
- **Measured:** temp mb 8.43; memory java mb 77.79; memory java change mb 0.033; memory native mb 337; memory native change mb 0.004; screen frames 0; screen dropped frames 0; screen longest frame ms 0

### Each preset on the camera

#### PRE-SHOT-01: Daily: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-02: Daylight RAW: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-03: Portrait 3x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-04: Night: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-05: Tripod night RAW: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-06: Action: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-07: Zoom 5x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-08: Video 4K30: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-09: Golden hour: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-10: Landscape: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-11: Architecture 0.6x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-12: Portrait 3x warm: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-13: Food: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-14: Close-up / macro: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-15: Concert: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-16: Kids & pets: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-17: Night city: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge SMART; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-18: Selfie natural: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-19: Selfie bright: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-20: Selfie warm glow: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-21: Selfie portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-22: Selfie beauty: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-23: Selfie night: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-24: Reels 1080p: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-25: Vlog selfie: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Record 2 seconds and stop 5. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-26: Cinematic 24: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-27: Cinematic flat: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-28: Cinematic night: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-29: Smooth 60: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-30: Slow-mo 240: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-31: Slow-mo 120: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-32: Beauty portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-33: Vivid everyday: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-34: True tone: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-35: Mono street: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-36: Film 400: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-37: Vivid: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-38: Muted fade: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-39: Selfie B&W: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-40: Cinematic B&W: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-41: Cinematic film: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-42: HDR 60: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-43: Vlog walk: records on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-44: Moon: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-45: Sport 5x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-46: Street zone focus: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-47: Backlit portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-48: Snow & beach: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-49: Smart photo: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-50: Night stack: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-51: HDR merge: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-52: Original: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Area:** Each preset on the camera
- **Started:** 2026-12-28 16:02:43
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Original; id builtin.original; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

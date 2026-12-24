# PresetCam full self-test

- **Run:** 20261224_203704, started 2026-12-24 20:37:04
- **State:** Finished, 432 of 432 cases done, 0 left, 7m 12s of testing
- **App:** 1.22.1-all (41)
- **Phone:** Google sdk_gphone64_x86_64, Android Android 17 (API 37), screen 1080 x 2400 px, 420 dpi
- **Results:** 302 pass, 34 warning, 29 fail, 0 error, 67 skipped

## Summary by area

| Area | Cases | Done | Pass | Warn | Fail | Error | Skip | Time |
|---|---|---|---|---|---|---|---|---|
| Camera modes and zoom | 23 | 23 | 4 | 0 | 7 | 0 | 12 | 1m 43s |
| Presets | 102 | 102 | 93 | 9 | 0 | 0 | 0 | 53s |
| Looks | 19 | 19 | 12 | 7 | 0 | 0 | 0 | 30s |
| Editor sliders | 97 | 97 | 95 | 1 | 1 | 0 | 0 | 1m 41s |
| Editor tools | 41 | 41 | 36 | 2 | 3 | 0 | 0 | 14s |
| Portrait tools | 32 | 32 | 19 | 0 | 13 | 0 | 0 | 15s |
| AI tools | 7 | 7 | 2 | 0 | 1 | 0 | 4 | 2s |
| Saving and export | 5 | 5 | 3 | 2 | 0 | 0 | 0 | 7s |
| Engine and speed | 5 | 5 | 3 | 1 | 1 | 0 | 0 | 1m 3s |
| User experience | 40 | 40 | 30 | 9 | 1 | 0 | 0 | 36s |
| Usability | 10 | 10 | 5 | 3 | 2 | 0 | 0 | 0s |
| Each preset on the camera | 51 | 51 | 0 | 0 | 0 | 0 | 51 | 0s |

## Problems (63)

- **CAM-MODE-01** Fail, P0 blocker: Auto mode takes a photo. No photo: The camera did not switch to Auto
- **CAM-MODE-02** Fail, P1 major: Photo mode takes a photo. Took 9566 ms to save (aim under 1500 ms)
- **CAM-MODE-03** Fail, P1 major: Pro mode takes a photo. Took 5771 ms to save (aim under 1500 ms)
- **CAM-MODE-06** Fail, P1 major: Beauty mode takes a photo. Took 29927 ms to save (aim under 3000 ms)
- **CAM-MODE-07** Fail, P1 major: RAW HDR mode takes a photo. No photo: The RAW burst could not be captured
- **CAM-ZOOM-02** Fail, P1 major: Photo at 1x. Took 8014 ms to save (aim under 1500 ms)
- **CAM-FRONT-01** Fail, P1 major: Front camera takes a selfie. No photo: The camera is restarting. Take the photo again in a moment
- **DEV-033** Fail, P1 major: Colour > Yellow luminance. Expected brighter in its colour band as the value goes up, measured the opposite
- **USE-03** Fail, P1 major: Shutter to saved photo is quick. 8790 ms is over the 3000 ms limit
- **TOOL-32** Fail, P2 minor: Tool Noise (painted). The painted area hardly changed (RMSE 0.80)
- **TOOL-34** Fail, P2 minor: Tool Colour noise (painted). The painted area hardly changed (RMSE 1.02)
- **TOOL-38** Fail, P2 minor: Tool Defringe (painted). The painted area hardly changed (RMSE 0.99)
- **POR-03** Fail, P2 minor: Acne (Auto). The face hardly changed (RMSE 0.00)
- **POR-04** Fail, P2 minor: Acne (Manual). The painted area hardly changed (RMSE 0.00)
- **POR-05** Fail, P2 minor: Skin tone (Auto). The face hardly changed (RMSE 0.27)
- **POR-09** Fail, P2 minor: Dark circles (Auto). The face hardly changed (RMSE 0.30)
- **POR-11** Fail, P2 minor: Whiten (Auto). The face hardly changed (RMSE 0.14)
- **POR-13** Fail, P2 minor: Eyes (Auto). The face hardly changed (RMSE 0.06)
- **POR-15** Fail, P2 minor: Eye size (Auto). The face hardly changed (RMSE 0.21)
- **POR-20** Fail, P2 minor: Contour (Auto). The face hardly changed (RMSE 0.22)
- **POR-22** Fail, P2 minor: Makeup (Auto). The face hardly changed (RMSE 0.17)
- **POR-23** Fail, P2 minor: Teeth fix (Auto). The face hardly changed (RMSE 0.15)
- **POR-24** Fail, P2 minor: Hair (Auto). The face hardly changed (RMSE 0.07)
- **POR-27** Fail, P2 minor: Nose (Auto). The face hardly changed (RMSE 0.16)
- **POR-31** Fail, P2 minor: Body (Auto). Paint over the part to slim
- **AI-07** Fail, P2 minor: Lens blur (built in). Couldn't find the subject
- **ENG-05** Fail, P2 minor: Slider preview speed. 429 ms is over the 400 ms limit
- **UX-CAM-TAP** Fail, P2 minor: Camera tap targets are big enough. "Show looks" is 36 x 36 dp
- **USE-07** Fail, P2 minor: Editor sliders feel live. 429 ms is over the 400 ms limit
- **PRE-RND-13** Warning, P2 minor: Food: colour on the sample photos. astronaut: 12.6% more of the picture is blown to white
- **PRE-RND-19** Warning, P2 minor: Selfie bright: colour on the sample photos. astronaut: 12.2% more of the picture is blown to white
- **PRE-RND-20** Warning, P2 minor: Selfie warm glow: colour on the sample photos. astronaut: 11.6% more of the picture is blown to white
- **PRE-RND-22** Warning, P2 minor: Selfie beauty: colour on the sample photos. astronaut: 10.8% more of the picture is blown to white
- **PRE-RND-25** Warning, P2 minor: Vlog selfie: colour on the sample photos. astronaut: 12.2% more of the picture is blown to white
- **PRE-RND-32** Warning, P2 minor: Beauty portrait: colour on the sample photos. astronaut: 10.8% more of the picture is blown to white
- **PRE-RND-33** Warning, P2 minor: Vivid everyday: colour on the sample photos. astronaut: 10.6% more of the picture is blown to white
- **PRE-RND-34** Warning, P2 minor: True tone: colour on the sample photos. coffee: 8.4% more of the picture is blown to white
- **PRE-RND-43** Warning, P2 minor: Vlog walk: colour on the sample photos. astronaut: 12.2% more of the picture is blown to white
- **LOOK-03** Warning, P2 minor: Look Bright & airy. astronaut: 12.2% more of the picture is blown to white
- **LOOK-09** Warning, P2 minor: Look Golden hour. astronaut: 11.6% more of the picture is blown to white
- **LOOK-11** Warning, P2 minor: Look Fresh food. astronaut: 12.6% more of the picture is blown to white
- **LOOK-15** Warning, P2 minor: Look Mono red filter. coffee: Brightness jumps by 51 levels
- **LOOK-17** Warning, P2 minor: Look Vivid pop. astronaut: 10.6% more of the picture is blown to white
- **LOOK-18** Warning, P2 minor: Look True tone. coffee: 8.4% more of the picture is blown to white
- **LOOK-19** Warning, P2 minor: Look Soft glow. astronaut: 10.8% more of the picture is blown to white
- **DEV-MIX-07** Warning, P2 minor: Combined edit: Strong (stress). chart: Brightness jumps by 45 levels
- **TOOL-29** Warning, P2 minor: Tool Sharpen. Clips 9% more highlights at half strength
- **TOOL-39** Warning, P2 minor: Tool Halation. Clips 10% more highlights at half strength
- **EXP-03** Warning, P2 minor: Save as PNG. Saving took 2276 ms (aim under 1500 ms)
- **EXP-04** Warning, P2 minor: Save as WEBP lossless. Saving took 2909 ms (aim under 1500 ms)
- **ENG-02** Warning, P2 minor: Full-size develop speed. 2654 ms; aim under 2500 ms
- **UX-CAM-OVERLAP** Warning, P2 minor: Camera controls do not overlap. "Preset Daily. Show presets" overlaps "Preset strength 100%"
- **UX-SET-TAP** Warning, P2 minor: Settings tap targets are big enough. "Capture priority Best quality: the camer" is 379 x 6 dp
- **UX-SET-CONTRAST** Warning, P2 minor: Settings text has enough contrast. "Needs a camera with separate l" has contrast 2.2:1
- **UX-EDI-TAP** Warning, P2 minor: Editor tap targets are big enough. "Save" is 77 x 44 dp
- **UX-EDI-CONTRAST** Warning, P2 minor: Editor text has enough contrast. "Save" has contrast 3.6:1
- **UX-GAL-CONTRAST** Warning, P2 minor: Gallery text has enough contrast. "5 photos, 2 videos" has contrast 1.2:1
- **UX-GAL-OVERLAP** Warning, P2 minor: Gallery controls do not overlap. "PresetCam" overlaps "Self-test 413 of 432 · UX-GAL-OVERLAP"
- **UX-SEL-TAP** Warning, P2 minor: Self-test tap targets are big enough. "All" is 44 x 48 dp
- **UX-SEL-CONTRAST** Warning, P2 minor: Self-test text has enough contrast. "Full self-test" has contrast 1.0:1
- **USE-02** Warning, P2 minor: Main actions are one tap from the camera. Not found on the camera screen: settings
- **USE-09** Warning, P3 cosmetic: Few steps from shot to edit. Takes 3 taps; 2 is the aim
- **USE-10** Warning, P3 cosmetic: Buttons follow one style. UX-CAM-TAP: 19 tap targets, 4 under 48 dp

## All cases

### Camera modes and zoom

#### CAM-MODE-01: Auto mode takes a photo

- **Status:** Fail, 10020 ms
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Auto; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Auto 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Auto photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Auto at 1x: no photo, The camera did not switch to Auto
- **Measured:** silent 0
- **Problem:** No photo: The camera did not switch to Auto

#### CAM-MODE-02: Photo mode takes a photo

- **Status:** Fail, 11928 ms
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Photo; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Photo 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Photo photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Photo at 1x: 1.2 MP photo, saved in 9566 ms, brightness 101, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 2 ms; shutter to frames 3218 ms; shutter to saved 9566 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.75; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.27; shutter to saved ms 9566; silent 0
- **Problem:** Took 9566 ms to save (aim under 1500 ms)
- **Remark:** Saved as JPEG
- **Remark:** JPEG
- **Remark:** Noise 47.7
- **Pictures:** images/CAM-MODE-02_photo_1.0x.jpg

#### CAM-MODE-03: Pro mode takes a photo

- **Status:** Fail, 7591 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Pro; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Pro 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Pro photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Pro at 1x: 1.2 MP photo, saved in 5771 ms, brightness 101, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 0 ms; shutter to frames 2118 ms; shutter to saved 5771 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.75; saturation 0.301; clip high pct 0; clip low pct 0; sharpness 4.31; shutter to saved ms 5771; silent 0
- **Problem:** Took 5771 ms to save (aim under 1500 ms)
- **Remark:** Saved as JPEG
- **Remark:** JPEG
- **Remark:** Noise 47.7
- **Pictures:** images/CAM-MODE-03_pro_1.0x.jpg

#### CAM-MODE-04: Night mode takes a photo

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Night; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Night 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Night photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Night isn't offered on this phone
- **Remark:** The phone lacks what Night needs

#### CAM-MODE-05: Portrait mode takes a photo

- **Status:** Skipped, 1 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Portrait; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Portrait 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Portrait photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Portrait isn't offered on this phone
- **Remark:** The phone lacks what Portrait needs

#### CAM-MODE-06: Beauty mode takes a photo

- **Status:** Fail, 32240 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Beauty; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to Beauty 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A Beauty photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** Beauty at 1x: 1.2 MP photo, saved in 29927 ms, brightness 100, 0.0% clipped
- **Timings:** bind 0 ms; zoom apply 0 ms; shutter to frames 9320 ms; shutter to saved 29927 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 100; contrast std 47.72; saturation 0.304; clip high pct 0; clip low pct 0; sharpness 4.28; shutter to saved ms 29927; silent 0
- **Problem:** Took 29927 ms to save (aim under 3000 ms)
- **Remark:** Saved as JPEG
- **Remark:** No face found: saved without retouch; JPEG
- **Remark:** Noise 47.7
- **Pictures:** images/CAM-MODE-06_beauty_1.0x.jpg

#### CAM-MODE-07: RAW HDR mode takes a photo

- **Status:** Fail, 6726 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode RAW HDR; zoom 1x; lens back
- **Steps:** 1. Open the camera on the back lens 2. Switch to RAW HDR 3. Set zoom to 1x and wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the saved photo: size, brightness, sharpness and clipping
- **Expected:** A RAW HDR photo is saved; it is not black, white or blurred; time to save is reported
- **Actual:** RAW HDR at 1x: no photo, The RAW burst could not be captured
- **Timings:** bind 1566 ms; zoom apply 0 ms; shutter to saved 4245 ms
- **Measured:** silent 0
- **Problem:** No photo: The RAW burst could not be captured

#### CAM-ZOOM-01: Photo at 0.6x

- **Status:** Skipped, 65 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 0.6x
- **Steps:** 1. Switch to Photo 2. Set zoom to 0.6x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 0.6x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 0.6x is outside it

#### CAM-ZOOM-02: Photo at 1x

- **Status:** Fail, 11218 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 1x
- **Steps:** 1. Switch to Photo 2. Set zoom to 1x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 1x from the right lens
- **Actual:** Photo at 1x: 1.2 MP photo, saved in 8014 ms, brightness 101, 0.0% clipped
- **Timings:** bind 838 ms; zoom apply 0 ms; shutter to frames 3152 ms; shutter to saved 8014 ms
- **Measured:** width px 960; height px 1280; megapixels 1.23; mean luma 101; contrast std 47.68; saturation 0.303; clip high pct 0; clip low pct 0; sharpness 4.28; shutter to saved ms 8014; silent 0
- **Problem:** Took 8014 ms to save (aim under 1500 ms)
- **Remark:** Saved as JPEG
- **Remark:** JPEG
- **Remark:** Noise 47.7
- **Pictures:** images/CAM-ZOOM-02_photo_1.0x.jpg

#### CAM-ZOOM-03: Photo at 2x

- **Status:** Skipped, 1 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 2x
- **Steps:** 1. Switch to Photo 2. Set zoom to 2x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 2x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 2x is outside it

#### CAM-ZOOM-04: Photo at 3x

- **Status:** Skipped, 1 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 3x
- **Steps:** 1. Switch to Photo 2. Set zoom to 3x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 3x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 3x is outside it

#### CAM-ZOOM-05: Photo at 5x

- **Status:** Skipped, 0 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** mode Photo; zoom 5x
- **Steps:** 1. Switch to Photo 2. Set zoom to 5x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 5x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 5x is outside it

#### CAM-ZOOM-06: Photo at 10x

- **Status:** Skipped, 0 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 10x
- **Steps:** 1. Switch to Photo 2. Set zoom to 10x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 10x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 10x is outside it

#### CAM-ZOOM-07: Photo at 30x

- **Status:** Skipped, 1 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 30x
- **Steps:** 1. Switch to Photo 2. Set zoom to 30x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 30x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 30x is outside it

#### CAM-ZOOM-08: Photo at 100x

- **Status:** Skipped, 1 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode Photo; zoom 100x
- **Steps:** 1. Switch to Photo 2. Set zoom to 100x (skipped if the phone cannot reach it) 3. Wait for the lens switch and focus to settle 4. Press the shutter and wait for the save 5. Check which lens took it, sharpness, noise and time to save
- **Expected:** A sharp, well-exposed photo at 100x from the right lens
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 100x is outside it

#### CAM-RAWZ-01: RAW HDR at 3x

- **Status:** Skipped, 0 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode RAW HDR; zoom 3x
- **Steps:** 1. Switch to RAW HDR 2. Set zoom to 3x 3. Press the shutter 4. Check the merged photo
- **Expected:** The RAW burst is merged into a clean photo at 3x
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 3x is outside it

#### CAM-RAWZ-02: RAW HDR at 5x

- **Status:** Skipped, 1 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** mode RAW HDR; zoom 5x
- **Steps:** 1. Switch to RAW HDR 2. Set zoom to 5x 3. Press the shutter 4. Check the merged photo
- **Expected:** The RAW burst is merged into a clean photo at 5x
- **Actual:** This phone's zoom runs from 1x to 1x
- **Remark:** 5x is outside it

#### CAM-FRONT-01: Front camera takes a selfie

- **Status:** Fail, 9166 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Photo; lens front
- **Steps:** 1. Switch to the front camera 2. Switch to Photo 3. Press the shutter 4. Switch back to the back camera
- **Expected:** A selfie is saved and the camera returns to the back lens
- **Actual:** Front camera: no photo, The camera is restarting. Take the photo again in a moment
- **Timings:** bind 0 ms; zoom apply 2 ms; shutter to saved 7213 ms
- **Measured:** silent 0
- **Problem:** No photo: The camera is restarting. Take the photo again in a moment

#### CAM-SWITCH-01: Mode switching speed

- **Status:** Pass, 3137 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Switch through every mode on the strip 2. Time how long each switch takes until the camera is ready again
- **Expected:** Every switch is ready in under 1.2 s
- **Actual:** 7 switches, 419 ms on average, slowest raw_hdr at 702 ms
- **Timings:** to beauty 593 ms; to auto 10 ms; to photo 567 ms; to video 692 ms; to pro 363 ms; to pro video 8 ms; to raw hdr 702 ms
- **Measured:** average ms 419; switches 7

#### CAM-VID-01: Video records a clip

- **Status:** Pass, 6382 ms
- **Kind:** Functional; severity if it fails: P0 blocker
- **Config:** mode Video; length 3 s
- **Steps:** 1. Switch to Video 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Video: clip saved, started in 7 ms, saved 2160 ms after stop
- **Timings:** start recording 7 ms; stop to saved 2160 ms
- **Measured:** silent 0; start recording ms 7; stop to saved ms 2160
- **Remark:** Recorded 3 s; the recorder reported the file finished

#### CAM-VID-02: Pro video records a clip

- **Status:** Pass, 5353 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Pro video; length 3 s
- **Steps:** 1. Switch to Pro video 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Pro video: clip saved, started in 25 ms, saved 1073 ms after stop
- **Timings:** start recording 25 ms; stop to saved 1073 ms
- **Measured:** silent 0; start recording ms 25; stop to saved ms 1073
- **Remark:** Recorded 3 s; the recorder reported the file finished

#### CAM-VID-03: Slow motion records a clip

- **Status:** Skipped, 1 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** mode Slow motion; length 3 s
- **Steps:** 1. Switch to Slow motion 2. Press the shutter to start recording 3. Record for about 3 seconds 4. Press the shutter to stop and wait for the save
- **Expected:** Recording starts and stops on the shutter, the clip is saved, start and stop times are reported
- **Actual:** Slow motion isn't offered on this phone
- **Remark:** The phone lacks what Slow motion needs

#### CAM-PANO-01: Panorama is offered

- **Status:** Pass, 1 ms
- **Kind:** Functional; severity if it fails: P3 cosmetic
- **Config:** mode Panorama
- **Steps:** 1. Check Panorama is on the mode strip and can be selected
- **Expected:** Panorama can be selected; the sweep itself needs the phone to turn, so it is left for a hand test
- **Actual:** Panorama is on the mode strip
- **Remark:** The sweep needs the phone to turn: test it by hand

### Presets

#### PRE-CHK-01: Daily: settings work on this phone

- **Status:** Pass, 84 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Daily: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-01: Daily: colour on the sample photos

- **Status:** Pass, 1489 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Daily: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-01_results.png

#### PRE-CHK-02: Daylight RAW: settings work on this phone

- **Status:** Pass, 9 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Daylight RAW: works, with 1 adjustment for this phone
- **Timings:** check 1 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: This camera has no Daylight white balance, so it is automatic

#### PRE-RND-02: Daylight RAW: colour on the sample photos

- **Status:** Pass, 774 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Daylight RAW: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 3 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 249
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-02_results.png

#### PRE-CHK-03: Portrait 3x: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Portrait 3x: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2
- **Remark:** This phone adjusts: Portrait processing isn't offered on this camera, so a standard photo is taken
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-03: Portrait 3x: colour on the sample photos

- **Status:** Pass, 830 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Portrait 3x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 10 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-03_results.png

#### PRE-CHK-04: Night: settings work on this phone

- **Status:** Pass, 8 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: Night processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-04: Night: colour on the sample photos

- **Status:** Pass, 843 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-04_results.png

#### PRE-CHK-05: Tripod night RAW: settings work on this phone

- **Status:** Pass, 7 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Tripod night RAW: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-05: Tripod night RAW: colour on the sample photos

- **Status:** Pass, 867 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Tripod night RAW: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-05_results.png

#### PRE-CHK-06: Action: settings work on this phone

- **Status:** Pass, 6 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Action: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-06: Action: colour on the sample photos

- **Status:** Pass, 754 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Action: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-06_results.png

#### PRE-CHK-07: Zoom 5x: settings work on this phone

- **Status:** Pass, 6 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Zoom 5x: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: 5x is outside this camera's range, so 1x is used

#### PRE-RND-07: Zoom 5x: colour on the sample photos

- **Status:** Pass, 718 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Zoom 5x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-07_results.png

#### PRE-CHK-08: Video 4K30: settings work on this phone

- **Status:** Pass, 13 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Video 4K30: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-08: Video 4K30: colour on the sample photos

- **Status:** Pass, 773 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Video 4K30: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-08_results.png

#### PRE-CHK-09: Golden hour: settings work on this phone

- **Status:** Pass, 8 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Golden hour: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: This camera has no Daylight white balance, so it is automatic

#### PRE-RND-09: Golden hour: colour on the sample photos

- **Status:** Pass, 2469 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Golden hour: 5 of 5 pictures fine (chart: change 14.3, brightness 125 to 131, contrast 74 to 74, saturation 0.18 to 0.29)
- **Timings:** render chart 472 ms; render astronaut 863 ms; render coffee 346 ms; render chelsea 247 ms; render rocket 207 ms
- **Measured:** chart change rmse 14.31; chart mean luma before 125; chart mean luma after 131; chart contrast before 73.52; chart contrast after 74.47; chart saturation before 0.183; chart saturation after 0.291; chart warmth shift 21.93; chart clip high before pct 0.063; chart clip high after pct 0.459; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 80.63; chart shadow detail kept pct 99.34; chart ramp step before 1.00; chart ramp step after 1.30; chart skin hue drift deg 0.558; astronaut change rmse 10.80; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 78.02; astronaut saturation before 0.357; astronaut saturation after 0.396; astronaut warmth shift 12.88; astronaut clip high before pct 0.861; astronaut clip high after pct 1.11; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.35; coffee change rmse 12.22; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 61.21; coffee saturation before 0.727; coffee saturation after 0.736; coffee warmth shift 13.09; coffee clip high before pct 0.270; coffee clip high after pct 0.022; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.093; chelsea change rmse 12.54; chelsea mean luma before 117; chelsea mean luma after 129; chelsea contrast before 32.14; chelsea contrast after 34.03; chelsea saturation before 0.432; chelsea saturation after 0.446; chelsea warmth shift 9.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.973; rocket change rmse 7.53; rocket mean luma before 56.39; rocket mean luma after 60.72; rocket contrast before 32.30; rocket contrast after 33.87; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift 13.46; rocket clip high before pct 0.298; rocket clip high after pct 0.349; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.373; speed mp per s 0.449
- **Remark:** Look Golden hour, filter strength 60.00%, skin protection on
- **Pictures:** images/PRE-RND-09_results.png

#### PRE-CHK-10: Landscape: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Landscape: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-10: Landscape: colour on the sample photos

- **Status:** Pass, 485 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Landscape: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-10_results.png

#### PRE-CHK-11: Architecture 0.6x: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Architecture 0.6x: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: 0.6x is outside this camera's range, so 1x is used

#### PRE-RND-11: Architecture 0.6x: colour on the sample photos

- **Status:** Pass, 421 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Architecture 0.6x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-11_results.png

#### PRE-CHK-12: Portrait 3x warm: settings work on this phone

- **Status:** Pass, 3 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Portrait 3x warm: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-12: Portrait 3x warm: colour on the sample photos

- **Status:** Pass, 2439 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Portrait 3x warm: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 335 ms; render astronaut 660 ms; render coffee 423 ms; render chelsea 338 ms; render rocket 419 ms
- **Measured:** chart change rmse 18.85; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.16; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.98; chart clip high before pct 0.063; chart clip high after pct 0.124; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 79.98; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 13.97; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.90; astronaut saturation before 0.357; astronaut saturation after 0.383; astronaut warmth shift 13.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.20; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.49; coffee change rmse 13.40; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.63; coffee saturation before 0.727; coffee saturation after 0.681; coffee warmth shift 7.00; coffee clip high before pct 0.270; coffee clip high after pct 1.51; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.504; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.66; rocket mean luma before 56.39; rocket mean luma after 66.48; rocket contrast before 32.30; rocket contrast after 30.64; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.66; rocket clip high before pct 0.298; rocket clip high after pct 0.379; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.406
- **Remark:** Look Warm film, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-12_results.png

#### PRE-CHK-13: Food: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Food: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: 2x is outside this camera's range, so 1x is used

#### PRE-RND-13: Food: colour on the sample photos

- **Status:** Warning, 1317 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Food: 3 of 5 pictures fine (chart: change 20.3, brightness 125 to 135, contrast 74 to 80, saturation 0.18 to 0.29)
- **Timings:** render chart 190 ms; render astronaut 309 ms; render coffee 206 ms; render chelsea 158 ms; render rocket 206 ms
- **Measured:** chart change rmse 20.30; chart mean luma before 125; chart mean luma after 135; chart contrast before 73.52; chart contrast after 79.67; chart saturation before 0.183; chart saturation after 0.294; chart warmth shift 19.74; chart clip high before pct 0.063; chart clip high after pct 9.72; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 59.19; chart shadow detail kept pct 87.03; chart ramp step before 1.00; chart ramp step after 1.70; chart skin hue drift deg 1.10; astronaut change rmse 18.98; astronaut mean luma before 113; astronaut mean luma after 127; astronaut contrast before 75.37; astronaut contrast after 83.89; astronaut saturation before 0.357; astronaut saturation after 0.394; astronaut warmth shift 12.22; astronaut clip high before pct 0.861; astronaut clip high after pct 13.46; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 0.914; coffee change rmse 22.94; coffee mean luma before 98.31; coffee mean luma after 116; coffee contrast before 58.28; coffee contrast after 67.15; coffee saturation before 0.727; coffee saturation after 0.745; coffee warmth shift 19.48; coffee clip high before pct 0.270; coffee clip high after pct 13.97; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.362; chelsea change rmse 23.96; chelsea mean luma before 117; chelsea mean luma after 140; chelsea contrast before 32.14; chelsea contrast after 37.77; chelsea saturation before 0.432; chelsea saturation after 0.453; chelsea warmth shift 16.14; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.30; rocket change rmse 9.17; rocket mean luma before 56.39; rocket mean luma after 56.81; rocket contrast before 32.30; rocket contrast after 38.60; rocket saturation before 0.623; rocket saturation after 0.679; rocket warmth shift -3.44; rocket clip high before pct 0.298; rocket clip high after pct 1.34; rocket clip low before pct 0.090; rocket clip low after pct 0.074; rocket skin hue drift deg 0.105; speed mp per s 0.849
- **Problem:** astronaut: 12.6% more of the picture is blown to white
- **Problem:** coffee: 13.7% more of the picture is blown to white
- **Remark:** 5.6% more of the picture reaches full brightness in one colour channel
- **Remark:** Highlights are compressed (59% of their detail kept)
- **Remark:** Look Fresh food, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-13_results.png

#### PRE-CHK-14: Close-up / macro: settings work on this phone

- **Status:** Pass, 3 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Close-up / macro: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-14: Close-up / macro: colour on the sample photos

- **Status:** Pass, 306 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Close-up / macro: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-14_results.png

#### PRE-CHK-15: Concert: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Concert: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2
- **Remark:** This phone adjusts: 2x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-15: Concert: colour on the sample photos

- **Status:** Pass, 299 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Concert: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-15_results.png

#### PRE-CHK-16: Kids & pets: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Kids & pets: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-16: Kids & pets: colour on the sample photos

- **Status:** Pass, 295 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Kids & pets: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-16_results.png

#### PRE-CHK-17: Night city: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night city: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-17: Night city: colour on the sample photos

- **Status:** Pass, 1344 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night city: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 206 ms; render astronaut 317 ms; render coffee 205 ms; render chelsea 163 ms; render rocket 214 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 78.00; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.50; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.78; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.12; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.52; astronaut clip high before pct 0.861; astronaut clip high after pct 0.008; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.11; coffee mean luma before 98.31; coffee mean luma after 84.24; coffee contrast before 58.28; coffee contrast after 63.69; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.26; coffee clip high before pct 0.270; coffee clip high after pct 0.420; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.964; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.47; rocket contrast before 32.30; rocket contrast after 32.01; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.52; rocket clip high before pct 0.298; rocket clip high after pct 0.394; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.831
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Night tungsten, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-17_results.png

#### PRE-CHK-18: Selfie natural: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie natural: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-18: Selfie natural: colour on the sample photos

- **Status:** Pass, 287 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie natural: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-18_results.png

#### PRE-CHK-19: Selfie bright: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie bright: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-19: Selfie bright: colour on the sample photos

- **Status:** Warning, 1331 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie bright: 3 of 5 pictures fine (chart: change 31.4, brightness 125 to 151, contrast 74 to 75, saturation 0.18 to 0.18)
- **Timings:** render chart 173 ms; render astronaut 322 ms; render coffee 203 ms; render chelsea 166 ms; render rocket 205 ms
- **Measured:** chart change rmse 31.41; chart mean luma before 125; chart mean luma after 151; chart contrast before 73.52; chart contrast after 75.37; chart saturation before 0.183; chart saturation after 0.184; chart warmth shift -5.39; chart clip high before pct 0.063; chart clip high after pct 1.65; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 46.70; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 1.98; astronaut change rmse 27.72; astronaut mean luma before 113; astronaut mean luma after 139; astronaut contrast before 75.37; astronaut contrast after 80.57; astronaut saturation before 0.357; astronaut saturation after 0.297; astronaut warmth shift 0.427; astronaut clip high before pct 0.861; astronaut clip high after pct 13.04; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.35; coffee change rmse 32.96; coffee mean luma before 98.31; coffee mean luma after 130; coffee contrast before 58.28; coffee contrast after 63.85; coffee saturation before 0.727; coffee saturation after 0.617; coffee warmth shift 6.07; coffee clip high before pct 0.270; coffee clip high after pct 15.36; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.77; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.12; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.007; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.75; rocket mean luma before 56.39; rocket mean luma after 86.56; rocket contrast before 32.30; rocket contrast after 36.90; rocket saturation before 0.623; rocket saturation after 0.559; rocket warmth shift -14.32; rocket clip high before pct 0.298; rocket clip high after pct 1.29; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.765; speed mp per s 0.833
- **Problem:** astronaut: 12.2% more of the picture is blown to white
- **Problem:** coffee: 15.1% more of the picture is blown to white
- **Remark:** Highlights are compressed (47% of their detail kept)
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-19_results.png

#### PRE-CHK-20: Selfie warm glow: settings work on this phone

- **Status:** Pass, 6 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie warm glow: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-20: Selfie warm glow: colour on the sample photos

- **Status:** Warning, 1335 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie warm glow: 3 of 5 pictures fine (chart: change 23.9, brightness 125 to 135, contrast 74 to 75, saturation 0.18 to 0.35)
- **Timings:** render chart 188 ms; render astronaut 308 ms; render coffee 208 ms; render chelsea 172 ms; render rocket 204 ms
- **Measured:** chart change rmse 23.85; chart mean luma before 125; chart mean luma after 135; chart contrast before 73.52; chart contrast after 75.17; chart saturation before 0.183; chart saturation after 0.352; chart warmth shift 36.54; chart clip high before pct 0.063; chart clip high after pct 13.86; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 68.53; chart shadow detail kept pct 98.76; chart ramp step before 1.00; chart ramp step after 1.51; chart skin hue drift deg 0.946; astronaut change rmse 17.99; astronaut mean luma before 113; astronaut mean luma after 127; astronaut contrast before 75.37; astronaut contrast after 79.88; astronaut saturation before 0.357; astronaut saturation after 0.421; astronaut warmth shift 21.50; astronaut clip high before pct 0.861; astronaut clip high after pct 12.48; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.93; coffee change rmse 20.36; coffee mean luma before 98.31; coffee mean luma after 115; coffee contrast before 58.28; coffee contrast after 63.24; coffee saturation before 0.727; coffee saturation after 0.741; coffee warmth shift 21.83; coffee clip high before pct 0.270; coffee clip high after pct 10.67; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.114; chelsea change rmse 20.89; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 35.32; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 16.47; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.33; rocket change rmse 12.54; rocket mean luma before 56.39; rocket mean luma after 63.60; rocket contrast before 32.30; rocket contrast after 34.96; rocket saturation before 0.623; rocket saturation after 0.428; rocket warmth shift 22.44; rocket clip high before pct 0.298; rocket clip high after pct 1.07; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.324; speed mp per s 0.837
- **Problem:** astronaut: 11.6% more of the picture is blown to white
- **Problem:** coffee: 10.4% more of the picture is blown to white
- **Remark:** 5.9% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Golden hour, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-20_results.png

#### PRE-CHK-21: Selfie portrait: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie portrait: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: Portrait processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-21: Selfie portrait: colour on the sample photos

- **Status:** Pass, 308 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie portrait: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-21_results.png

#### PRE-CHK-22: Selfie beauty: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie beauty: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-22: Selfie beauty: colour on the sample photos

- **Status:** Warning, 1318 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie beauty: 3 of 5 pictures fine (chart: change 22.0, brightness 125 to 140, contrast 74 to 71, saturation 0.18 to 0.21)
- **Timings:** render chart 184 ms; render astronaut 306 ms; render coffee 203 ms; render chelsea 156 ms; render rocket 205 ms
- **Measured:** chart change rmse 21.99; chart mean luma before 125; chart mean luma after 140; chart contrast before 73.52; chart contrast after 71.28; chart saturation before 0.183; chart saturation after 0.214; chart warmth shift 17.18; chart clip high before pct 0.063; chart clip high after pct 1.79; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 61.02; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.643; astronaut change rmse 23.03; astronaut mean luma before 113; astronaut mean luma after 134; astronaut contrast before 75.37; astronaut contrast after 76.07; astronaut saturation before 0.357; astronaut saturation after 0.324; astronaut warmth shift 9.13; astronaut clip high before pct 0.861; astronaut clip high after pct 11.65; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.274; coffee change rmse 29.15; coffee mean luma before 98.31; coffee mean luma after 126; coffee contrast before 58.28; coffee contrast after 59.08; coffee saturation before 0.727; coffee saturation after 0.628; coffee warmth shift 7.09; coffee clip high before pct 0.270; coffee clip high after pct 14.04; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.43; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.59; rocket mean luma before 56.39; rocket mean luma after 70.84; rocket contrast before 32.30; rocket contrast after 34.60; rocket saturation before 0.623; rocket saturation after 0.506; rocket warmth shift 6.44; rocket clip high before pct 0.298; rocket clip high after pct 1.10; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.141; speed mp per s 0.858
- **Problem:** astronaut: 10.8% more of the picture is blown to white
- **Problem:** coffee: 13.8% more of the picture is blown to white
- **Remark:** Look Soft glow, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-22_results.png

#### PRE-CHK-23: Selfie night: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie night: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: Night processing isn't offered on this camera, so a standard photo is taken

#### PRE-RND-23: Selfie night: colour on the sample photos

- **Status:** Pass, 291 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie night: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-23_results.png

#### PRE-CHK-24: Reels 1080p: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Reels 1080p: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-24: Reels 1080p: colour on the sample photos

- **Status:** Pass, 1368 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Reels 1080p: 5 of 5 pictures fine (chart: change 20.0, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 234 ms; render astronaut 324 ms; render coffee 214 ms; render chelsea 156 ms; render rocket 205 ms
- **Measured:** chart change rmse 20.00; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.35; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.08; chart clip high before pct 0.063; chart clip high after pct 1.73; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 62.21; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.11; astronaut change rmse 16.67; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.45; astronaut saturation before 0.357; astronaut saturation after 0.423; astronaut warmth shift 5.49; astronaut clip high before pct 0.861; astronaut clip high after pct 2.73; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.856; coffee change rmse 19.82; coffee mean luma before 98.31; coffee mean luma after 85.91; coffee contrast before 58.28; coffee contrast after 67.60; coffee saturation before 0.727; coffee saturation after 0.823; coffee warmth shift 3.62; coffee clip high before pct 0.270; coffee clip high after pct 7.23; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.848; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.21; rocket mean luma before 56.39; rocket mean luma after 29.61; rocket contrast before 32.30; rocket contrast after 34.20; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.28; rocket clip high before pct 0.298; rocket clip high after pct 0.772; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.58; speed mp per s 0.831
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** 7.0% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-24_results.png

#### PRE-CHK-25: Vlog selfie: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vlog selfie: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-25: Vlog selfie: colour on the sample photos

- **Status:** Warning, 1345 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vlog selfie: 3 of 5 pictures fine (chart: change 31.4, brightness 125 to 151, contrast 74 to 75, saturation 0.18 to 0.18)
- **Timings:** render chart 176 ms; render astronaut 314 ms; render coffee 224 ms; render chelsea 162 ms; render rocket 207 ms
- **Measured:** chart change rmse 31.41; chart mean luma before 125; chart mean luma after 151; chart contrast before 73.52; chart contrast after 75.37; chart saturation before 0.183; chart saturation after 0.184; chart warmth shift -5.39; chart clip high before pct 0.063; chart clip high after pct 1.65; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 46.70; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 1.98; astronaut change rmse 27.72; astronaut mean luma before 113; astronaut mean luma after 139; astronaut contrast before 75.37; astronaut contrast after 80.57; astronaut saturation before 0.357; astronaut saturation after 0.297; astronaut warmth shift 0.427; astronaut clip high before pct 0.861; astronaut clip high after pct 13.04; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.35; coffee change rmse 32.96; coffee mean luma before 98.31; coffee mean luma after 130; coffee contrast before 58.28; coffee contrast after 63.85; coffee saturation before 0.727; coffee saturation after 0.617; coffee warmth shift 6.07; coffee clip high before pct 0.270; coffee clip high after pct 15.36; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.77; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.12; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.007; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.75; rocket mean luma before 56.39; rocket mean luma after 86.56; rocket contrast before 32.30; rocket contrast after 36.90; rocket saturation before 0.623; rocket saturation after 0.559; rocket warmth shift -14.32; rocket clip high before pct 0.298; rocket clip high after pct 1.29; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.765; speed mp per s 0.823
- **Problem:** astronaut: 12.2% more of the picture is blown to white
- **Problem:** coffee: 15.1% more of the picture is blown to white
- **Remark:** Highlights are compressed (47% of their detail kept)
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-25_results.png

#### PRE-CHK-26: Cinematic 24: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic 24: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-26: Cinematic 24: colour on the sample photos

- **Status:** Pass, 1339 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic 24: 5 of 5 pictures fine (chart: change 21.3, brightness 125 to 122, contrast 74 to 79, saturation 0.18 to 0.34)
- **Timings:** render chart 204 ms; render astronaut 308 ms; render coffee 206 ms; render chelsea 165 ms; render rocket 210 ms
- **Measured:** chart change rmse 21.30; chart mean luma before 125; chart mean luma after 122; chart contrast before 73.52; chart contrast after 79.35; chart saturation before 0.183; chart saturation after 0.342; chart warmth shift -7.55; chart clip high before pct 0.063; chart clip high after pct 3.68; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 67.62; chart shadow detail kept pct 57.70; chart ramp step before 1.00; chart ramp step after 1.65; chart skin hue drift deg 0.578; astronaut change rmse 14.39; astronaut mean luma before 113; astronaut mean luma after 116; astronaut contrast before 75.37; astronaut contrast after 81.20; astronaut saturation before 0.357; astronaut saturation after 0.418; astronaut warmth shift 10.05; astronaut clip high before pct 0.861; astronaut clip high after pct 3.54; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.93; coffee change rmse 13.05; coffee mean luma before 98.31; coffee mean luma after 98.80; coffee contrast before 58.28; coffee contrast after 64.83; coffee saturation before 0.727; coffee saturation after 0.762; coffee warmth shift 3.27; coffee clip high before pct 0.270; coffee clip high after pct 6.51; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.82; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.01; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.02; rocket change rmse 31.00; rocket mean luma before 56.39; rocket mean luma after 36.09; rocket contrast before 32.30; rocket contrast after 34.57; rocket saturation before 0.623; rocket saturation after 0.872; rocket warmth shift 8.42; rocket clip high before pct 0.298; rocket clip high after pct 0.737; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.18; speed mp per s 0.840
- **Remark:** 4.0% more of the picture reaches full brightness in one colour channel
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Remark:** 6.2% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Teal & orange, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-26_results.png

#### PRE-CHK-27: Cinematic flat: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic flat: works, with 5 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 5
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera can't record HDR (HLG) video, so it records standard video
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-27: Cinematic flat: colour on the sample photos

- **Status:** Pass, 1337 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic flat: 5 of 5 pictures fine (chart: change 22.2, brightness 125 to 125, contrast 74 to 53, saturation 0.18 to 0.14)
- **Timings:** render chart 182 ms; render astronaut 309 ms; render coffee 204 ms; render chelsea 159 ms; render rocket 221 ms
- **Measured:** chart change rmse 22.22; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 52.90; chart saturation before 0.183; chart saturation after 0.136; chart warmth shift -3.32; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.63; chart shadow detail kept pct 80.21; chart ramp step before 1.00; chart ramp step after 0.966; chart skin hue drift deg 0.239; astronaut change rmse 23.68; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 53.84; astronaut saturation before 0.357; astronaut saturation after 0.240; astronaut warmth shift -12.73; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.104; coffee change rmse 24.20; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 41.19; coffee saturation before 0.727; coffee saturation after 0.515; coffee warmth shift -30.31; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.429; chelsea change rmse 12.97; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 22.57; chelsea saturation before 0.432; chelsea saturation after 0.315; chelsea warmth shift -16.98; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.281; rocket change rmse 21.92; rocket mean luma before 56.39; rocket mean luma after 76.44; rocket contrast before 32.30; rocket contrast after 23.51; rocket saturation before 0.623; rocket saturation after 0.409; rocket warmth shift 7.54; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.175; speed mp per s 0.836
- **Remark:** Look Flat, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-27_results.png

#### PRE-CHK-28: Cinematic night: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic night: works, with 5 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 5
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera has no Tungsten white balance, so it is automatic
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-28: Cinematic night: colour on the sample photos

- **Status:** Pass, 1336 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic night: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 212 ms; render astronaut 311 ms; render coffee 202 ms; render chelsea 160 ms; render rocket 203 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 78.00; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.50; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.78; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.12; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.52; astronaut clip high before pct 0.861; astronaut clip high after pct 0.008; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.11; coffee mean luma before 98.31; coffee mean luma after 84.24; coffee contrast before 58.28; coffee contrast after 63.69; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.26; coffee clip high before pct 0.270; coffee clip high after pct 0.420; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.964; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.47; rocket contrast before 32.30; rocket contrast after 32.01; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.52; rocket clip high before pct 0.298; rocket clip high after pct 0.394; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.852
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Night tungsten, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-28_results.png

#### PRE-CHK-29: Smooth 60: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Smooth 60: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 60 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-29: Smooth 60: colour on the sample photos

- **Status:** Pass, 270 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Smooth 60: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-29_results.png

#### PRE-CHK-30: Slow-mo 240: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Slow-mo 240: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 240 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-30: Slow-mo 240: colour on the sample photos

- **Status:** Pass, 298 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Slow-mo 240: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-30_results.png

#### PRE-CHK-31: Slow-mo 120: settings work on this phone

- **Status:** Pass, 3 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Slow-mo 120: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 120 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-31: Slow-mo 120: colour on the sample photos

- **Status:** Pass, 275 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Slow-mo 120: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-31_results.png

#### PRE-CHK-32: Beauty portrait: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Beauty portrait: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-32: Beauty portrait: colour on the sample photos

- **Status:** Warning, 1315 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Beauty portrait: 3 of 5 pictures fine (chart: change 22.0, brightness 125 to 140, contrast 74 to 71, saturation 0.18 to 0.21)
- **Timings:** render chart 180 ms; render astronaut 307 ms; render coffee 220 ms; render chelsea 159 ms; render rocket 203 ms
- **Measured:** chart change rmse 21.99; chart mean luma before 125; chart mean luma after 140; chart contrast before 73.52; chart contrast after 71.28; chart saturation before 0.183; chart saturation after 0.214; chart warmth shift 17.18; chart clip high before pct 0.063; chart clip high after pct 1.79; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 61.02; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.643; astronaut change rmse 23.03; astronaut mean luma before 113; astronaut mean luma after 134; astronaut contrast before 75.37; astronaut contrast after 76.07; astronaut saturation before 0.357; astronaut saturation after 0.324; astronaut warmth shift 9.13; astronaut clip high before pct 0.861; astronaut clip high after pct 11.65; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.274; coffee change rmse 29.15; coffee mean luma before 98.31; coffee mean luma after 126; coffee contrast before 58.28; coffee contrast after 59.08; coffee saturation before 0.727; coffee saturation after 0.628; coffee warmth shift 7.09; coffee clip high before pct 0.270; coffee clip high after pct 14.04; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.43; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.59; rocket mean luma before 56.39; rocket mean luma after 70.84; rocket contrast before 32.30; rocket contrast after 34.60; rocket saturation before 0.623; rocket saturation after 0.506; rocket warmth shift 6.44; rocket clip high before pct 0.298; rocket clip high after pct 1.10; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.141; speed mp per s 0.840
- **Problem:** astronaut: 10.8% more of the picture is blown to white
- **Problem:** coffee: 13.8% more of the picture is blown to white
- **Remark:** Look Soft glow, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-32_results.png

#### PRE-CHK-33: Vivid everyday: settings work on this phone

- **Status:** Pass, 6 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vivid everyday: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-33: Vivid everyday: colour on the sample photos

- **Status:** Warning, 1422 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vivid everyday: 3 of 5 pictures fine (chart: change 20.8, brightness 125 to 137, contrast 74 to 77, saturation 0.18 to 0.30)
- **Timings:** render chart 184 ms; render astronaut 318 ms; render coffee 205 ms; render chelsea 160 ms; render rocket 274 ms
- **Measured:** chart change rmse 20.80; chart mean luma before 125; chart mean luma after 137; chart contrast before 73.52; chart contrast after 77.04; chart saturation before 0.183; chart saturation after 0.295; chart warmth shift -4.75; chart clip high before pct 0.063; chart clip high after pct 9.89; chart clip low before pct 0.095; chart clip low after pct 0.089; chart highlight detail kept pct 60.09; chart shadow detail kept pct 110; chart ramp step before 1.00; chart ramp step after 1.48; chart skin hue drift deg 0.124; astronaut change rmse 19.42; astronaut mean luma before 113; astronaut mean luma after 127; astronaut contrast before 75.37; astronaut contrast after 83.46; astronaut saturation before 0.357; astronaut saturation after 0.376; astronaut warmth shift 4.66; astronaut clip high before pct 0.861; astronaut clip high after pct 11.44; astronaut clip low before pct 12.36; astronaut clip low after pct 12.07; astronaut skin hue drift deg 0.827; coffee change rmse 18.19; coffee mean luma before 98.31; coffee mean luma after 112; coffee contrast before 58.28; coffee contrast after 64.72; coffee saturation before 0.727; coffee saturation after 0.748; coffee warmth shift 21.04; coffee clip high before pct 0.270; coffee clip high after pct 9.01; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.426; chelsea change rmse 20.94; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 36.83; chelsea saturation before 0.432; chelsea saturation after 0.449; chelsea warmth shift 13.76; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.677; rocket change rmse 18.18; rocket mean luma before 56.39; rocket mean luma after 55.57; rocket contrast before 32.30; rocket contrast after 37.32; rocket saturation before 0.623; rocket saturation after 0.834; rocket warmth shift -26.10; rocket clip high before pct 0.298; rocket clip high after pct 0.906; rocket clip low before pct 0.090; rocket clip low after pct 0.079; rocket skin hue drift deg 1.05; speed mp per s 0.780
- **Problem:** astronaut: 10.6% more of the picture is blown to white
- **Problem:** coffee: 8.7% more of the picture is blown to white
- **Remark:** 7.3% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Vivid pop, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-33_results.png

#### PRE-CHK-34: True tone: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** True tone: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-34: True tone: colour on the sample photos

- **Status:** Warning, 1332 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** True tone: 4 of 5 pictures fine (chart: change 19.9, brightness 125 to 121, contrast 74 to 83, saturation 0.18 to 0.32)
- **Timings:** render chart 180 ms; render astronaut 313 ms; render coffee 216 ms; render chelsea 158 ms; render rocket 214 ms
- **Measured:** chart change rmse 19.95; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 82.80; chart saturation before 0.183; chart saturation after 0.322; chart warmth shift 22.85; chart clip high before pct 0.063; chart clip high after pct 7.28; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 63.57; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.67; chart skin hue drift deg 0.514; astronaut change rmse 15.84; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 84.29; astronaut saturation before 0.357; astronaut saturation after 0.435; astronaut warmth shift 13.58; astronaut clip high before pct 0.861; astronaut clip high after pct 6.19; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.14; coffee change rmse 15.53; coffee mean luma before 98.31; coffee mean luma after 95.96; coffee contrast before 58.28; coffee contrast after 67.16; coffee saturation before 0.727; coffee saturation after 0.808; coffee warmth shift 9.11; coffee clip high before pct 0.270; coffee clip high after pct 8.69; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.494; chelsea change rmse 13.08; chelsea mean luma before 117; chelsea mean luma after 114; chelsea contrast before 32.14; chelsea contrast after 42.46; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 12.78; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.955; rocket change rmse 26.32; rocket mean luma before 56.39; rocket mean luma after 35.53; rocket contrast before 32.30; rocket contrast after 35.21; rocket saturation before 0.623; rocket saturation after 0.806; rocket warmth shift 9.19; rocket clip high before pct 0.298; rocket clip high after pct 0.925; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.084; speed mp per s 0.829
- **Problem:** coffee: 8.4% more of the picture is blown to white
- **Remark:** 4.5% more of the picture reaches full brightness in one colour channel
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** 5.3% more of the picture reaches full brightness in one colour channel
- **Remark:** Look True tone, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-34_results.png

#### PRE-CHK-35: Mono street: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Mono street: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-35: Mono street: colour on the sample photos

- **Status:** Pass, 2407 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Mono street: 5 of 5 pictures fine (chart: change 35.5, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 317 ms; render astronaut 698 ms; render coffee 428 ms; render chelsea 338 ms; render rocket 430 ms
- **Measured:** chart change rmse 35.52; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.13; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 1.19; chart clip low before pct 0.095; chart clip low after pct 1.33; chart highlight detail kept pct 56.16; chart shadow detail kept pct 50.35; chart ramp step before 1.00; chart ramp step after 3.41; astronaut change rmse 36.35; astronaut mean luma before 113; astronaut mean luma after 118; astronaut contrast before 75.37; astronaut contrast after 85.78; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.660; astronaut clip low before pct 12.36; astronaut clip low after pct 12.35; coffee change rmse 51.86; coffee mean luma before 98.31; coffee mean luma after 101; coffee contrast before 58.28; coffee contrast after 68.06; coffee saturation before 0.727; coffee saturation after 0.000; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.022; coffee clip low before pct 0; coffee clip low after pct 0.003; chelsea change rmse 29.35; chelsea mean luma before 117; chelsea mean luma after 113; chelsea contrast before 32.14; chelsea contrast after 42.69; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.004; rocket change rmse 44.65; rocket mean luma before 56.39; rocket mean luma after 26.81; rocket contrast before 32.30; rocket contrast after 35.96; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.025; rocket clip low before pct 0.090; rocket clip low after pct 0.486; speed mp per s 0.394
- **Remark:** Highlights are compressed (56% of their detail kept)
- **Remark:** Shadows are compressed (50% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-35_results.png

#### PRE-CHK-36: Film 400: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Film 400: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-36: Film 400: colour on the sample photos

- **Status:** Pass, 2334 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Film 400: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 314 ms; render astronaut 621 ms; render coffee 407 ms; render chelsea 316 ms; render rocket 405 ms
- **Measured:** chart change rmse 18.85; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.16; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.98; chart clip high before pct 0.063; chart clip high after pct 0.124; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 79.98; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 13.97; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.90; astronaut saturation before 0.357; astronaut saturation after 0.383; astronaut warmth shift 13.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.20; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.49; coffee change rmse 13.40; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.63; coffee saturation before 0.727; coffee saturation after 0.681; coffee warmth shift 7.00; coffee clip high before pct 0.270; coffee clip high after pct 1.51; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.504; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.66; rocket mean luma before 56.39; rocket mean luma after 66.48; rocket contrast before 32.30; rocket contrast after 30.64; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.66; rocket clip high before pct 0.298; rocket clip high after pct 0.379; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.427
- **Remark:** Look Warm film, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-36_results.png

#### PRE-CHK-37: Vivid: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vivid: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-37: Vivid: colour on the sample photos

- **Status:** Pass, 1353 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vivid: 5 of 5 pictures fine (chart: change 20.0, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 190 ms; render astronaut 319 ms; render coffee 208 ms; render chelsea 158 ms; render rocket 230 ms
- **Measured:** chart change rmse 20.00; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.35; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.08; chart clip high before pct 0.063; chart clip high after pct 1.73; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 62.21; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.11; astronaut change rmse 16.67; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.45; astronaut saturation before 0.357; astronaut saturation after 0.423; astronaut warmth shift 5.49; astronaut clip high before pct 0.861; astronaut clip high after pct 2.73; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.856; coffee change rmse 19.82; coffee mean luma before 98.31; coffee mean luma after 85.91; coffee contrast before 58.28; coffee contrast after 67.60; coffee saturation before 0.727; coffee saturation after 0.823; coffee warmth shift 3.62; coffee clip high before pct 0.270; coffee clip high after pct 7.23; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.848; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.21; rocket mean luma before 56.39; rocket mean luma after 29.61; rocket contrast before 32.30; rocket contrast after 34.20; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.28; rocket clip high before pct 0.298; rocket clip high after pct 0.772; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.58; speed mp per s 0.816
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** 7.0% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-37_results.png

#### PRE-CHK-38: Muted fade: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Muted fade: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-38: Muted fade: colour on the sample photos

- **Status:** Pass, 2371 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Muted fade: 5 of 5 pictures fine (chart: change 23.2, brightness 125 to 129, contrast 74 to 56, saturation 0.18 to 0.22)
- **Timings:** render chart 315 ms; render astronaut 628 ms; render coffee 408 ms; render chelsea 341 ms; render rocket 411 ms
- **Measured:** chart change rmse 23.25; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 55.70; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift -0.410; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 70.00; chart shadow detail kept pct 61.86; chart ramp step before 1.00; chart ramp step after 1.60; chart skin hue drift deg 1.16; astronaut change rmse 22.66; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 55.72; astronaut saturation before 0.357; astronaut saturation after 0.315; astronaut warmth shift -7.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.50; coffee change rmse 20.68; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 43.26; coffee saturation before 0.727; coffee saturation after 0.553; coffee warmth shift -19.02; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.028; chelsea change rmse 9.39; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 24.99; chelsea saturation before 0.432; chelsea saturation after 0.364; chelsea warmth shift -8.82; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.29; rocket change rmse 19.99; rocket mean luma before 56.39; rocket mean luma after 75.53; rocket contrast before 32.30; rocket contrast after 23.40; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift -1.79; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.77; speed mp per s 0.418
- **Remark:** Look Matte fade, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-38_results.png

#### PRE-CHK-39: Selfie B&W: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Selfie B&W: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-39: Selfie B&W: colour on the sample photos

- **Status:** Pass, 2439 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Selfie B&W: 5 of 5 pictures fine (chart: change 35.9, brightness 125 to 116, contrast 74 to 85, saturation 0.18 to 0.00)
- **Timings:** render chart 346 ms; render astronaut 651 ms; render coffee 495 ms; render chelsea 330 ms; render rocket 422 ms
- **Measured:** chart change rmse 35.95; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.71; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.378; chart clip low before pct 0.095; chart clip low after pct 0.365; chart highlight detail kept pct 49.68; chart shadow detail kept pct 48.29; chart ramp step before 1.00; chart ramp step after 2.59; astronaut change rmse 38.24; astronaut mean luma before 113; astronaut mean luma after 124; astronaut contrast before 75.37; astronaut contrast after 86.69; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.770; astronaut clip low before pct 12.36; astronaut clip low after pct 12.58; coffee change rmse 53.79; coffee mean luma before 98.31; coffee mean luma after 112; coffee contrast before 58.28; coffee contrast after 68.55; coffee saturation before 0.727; coffee saturation after 0.000; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 29.57; chelsea mean luma before 117; chelsea mean luma after 119; chelsea contrast before 32.14; chelsea contrast after 42.92; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 47.24; rocket mean luma before 56.39; rocket mean luma after 24.90; rocket contrast before 32.30; rocket contrast after 37.43; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.023; rocket clip low before pct 0.090; rocket clip low after pct 0.466; speed mp per s 0.393
- **Remark:** Highlights are compressed (50% of their detail kept)
- **Remark:** Shadows are compressed (48% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-39_results.png

#### PRE-CHK-40: Cinematic B&W: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic B&W: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-40: Cinematic B&W: colour on the sample photos

- **Status:** Pass, 2404 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic B&W: 5 of 5 pictures fine (chart: change 37.3, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.00)
- **Timings:** render chart 341 ms; render astronaut 658 ms; render coffee 426 ms; render chelsea 335 ms; render rocket 434 ms
- **Measured:** chart change rmse 37.34; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.37; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 1.07; chart clip low before pct 0.095; chart clip low after pct 1.36; chart highlight detail kept pct 62.88; chart shadow detail kept pct 50.90; chart ramp step before 1.00; chart ramp step after 3.07; astronaut change rmse 37.28; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.43; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.667; astronaut clip low before pct 12.36; astronaut clip low after pct 12.96; coffee change rmse 53.74; coffee mean luma before 98.31; coffee mean luma after 85.90; coffee contrast before 58.28; coffee contrast after 67.63; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.073; coffee clip low before pct 0; coffee clip low after pct 0.017; chelsea change rmse 31.02; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.35; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.004; rocket change rmse 41.20; rocket mean luma before 56.39; rocket mean luma after 29.61; rocket contrast before 32.30; rocket contrast after 34.22; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.021; rocket clip low before pct 0.090; rocket clip low after pct 0.249; speed mp per s 0.403
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-40_results.png

#### PRE-CHK-41: Cinematic film: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Cinematic film: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4
- **Remark:** This phone adjusts: 4K isn't available here, so it records 720p
- **Remark:** This phone adjusts: 24 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic
- **Remark:** This phone adjusts: Standard stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-41: Cinematic film: colour on the sample photos

- **Status:** Pass, 2439 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Cinematic film: 5 of 5 pictures fine (chart: change 21.3, brightness 125 to 122, contrast 74 to 79, saturation 0.18 to 0.34)
- **Timings:** render chart 325 ms; render astronaut 662 ms; render coffee 450 ms; render chelsea 330 ms; render rocket 406 ms
- **Measured:** chart change rmse 21.30; chart mean luma before 125; chart mean luma after 122; chart contrast before 73.52; chart contrast after 79.35; chart saturation before 0.183; chart saturation after 0.343; chart warmth shift -7.55; chart clip high before pct 0.063; chart clip high after pct 4.00; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 68.10; chart shadow detail kept pct 57.99; chart ramp step before 1.00; chart ramp step after 2.43; chart skin hue drift deg 0.608; astronaut change rmse 14.42; astronaut mean luma before 113; astronaut mean luma after 116; astronaut contrast before 75.37; astronaut contrast after 81.20; astronaut saturation before 0.357; astronaut saturation after 0.419; astronaut warmth shift 10.03; astronaut clip high before pct 0.861; astronaut clip high after pct 3.51; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.94; coffee change rmse 13.08; coffee mean luma before 98.31; coffee mean luma after 98.79; coffee contrast before 58.28; coffee contrast after 64.84; coffee saturation before 0.727; coffee saturation after 0.762; coffee warmth shift 3.18; coffee clip high before pct 0.270; coffee clip high after pct 6.22; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.24; chelsea change rmse 9.93; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.04; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.01; rocket change rmse 30.95; rocket mean luma before 56.39; rocket mean luma after 36.12; rocket contrast before 32.30; rocket contrast after 34.56; rocket saturation before 0.623; rocket saturation after 0.867; rocket warmth shift 8.61; rocket clip high before pct 0.298; rocket clip high after pct 0.691; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.21; speed mp per s 0.404
- **Remark:** 3.8% more of the picture reaches full brightness in one colour channel
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Remark:** 5.9% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Teal & orange, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-41_results.png

#### PRE-CHK-42: HDR 60: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** HDR 60: works, with 4 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 4
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: 60 fps isn't available at this quality, so it records 30 fps
- **Remark:** This phone adjusts: This camera can't record HDR (HLG) video, so it records standard video
- **Remark:** This phone adjusts: Super steady stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-42: HDR 60: colour on the sample photos

- **Status:** Pass, 296 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** HDR 60: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-42_results.png

#### PRE-CHK-43: Vlog walk: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Vlog walk: works, with 3 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 3
- **Remark:** This phone adjusts: 0.6x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: 1080p isn't available here, so it records 720p
- **Remark:** This phone adjusts: Super steady stabilisation isn't available on this camera, so off is used: hold the phone steady or use a gimbal

#### PRE-RND-43: Vlog walk: colour on the sample photos

- **Status:** Warning, 1322 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Vlog walk: 3 of 5 pictures fine (chart: change 31.4, brightness 125 to 151, contrast 74 to 75, saturation 0.18 to 0.18)
- **Timings:** render chart 186 ms; render astronaut 319 ms; render coffee 206 ms; render chelsea 161 ms; render rocket 203 ms
- **Measured:** chart change rmse 31.41; chart mean luma before 125; chart mean luma after 151; chart contrast before 73.52; chart contrast after 75.37; chart saturation before 0.183; chart saturation after 0.184; chart warmth shift -5.39; chart clip high before pct 0.063; chart clip high after pct 1.65; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 46.70; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 1.98; astronaut change rmse 27.72; astronaut mean luma before 113; astronaut mean luma after 139; astronaut contrast before 75.37; astronaut contrast after 80.57; astronaut saturation before 0.357; astronaut saturation after 0.297; astronaut warmth shift 0.427; astronaut clip high before pct 0.861; astronaut clip high after pct 13.04; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.35; coffee change rmse 32.96; coffee mean luma before 98.31; coffee mean luma after 130; coffee contrast before 58.28; coffee contrast after 63.85; coffee saturation before 0.727; coffee saturation after 0.617; coffee warmth shift 6.07; coffee clip high before pct 0.270; coffee clip high after pct 15.36; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.77; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.12; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.007; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.75; rocket mean luma before 56.39; rocket mean luma after 86.56; rocket contrast before 32.30; rocket contrast after 36.90; rocket saturation before 0.623; rocket saturation after 0.559; rocket warmth shift -14.32; rocket clip high before pct 0.298; rocket clip high after pct 1.29; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.765; speed mp per s 0.840
- **Problem:** astronaut: 12.2% more of the picture is blown to white
- **Problem:** coffee: 15.1% more of the picture is blown to white
- **Remark:** Highlights are compressed (47% of their detail kept)
- **Remark:** Look Bright & airy, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-43_results.png

#### PRE-CHK-44: Moon: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Moon: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2
- **Remark:** This phone adjusts: 10x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-44: Moon: colour on the sample photos

- **Status:** Pass, 305 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Moon: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-44_results.png

#### PRE-CHK-45: Sport 5x: settings work on this phone

- **Status:** Pass, 3 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Sport 5x: works, with 2 adjustments for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 2
- **Remark:** This phone adjusts: 5x is outside this camera's range, so 1x is used
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-45: Sport 5x: colour on the sample photos

- **Status:** Pass, 284 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Sport 5x: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-45_results.png

#### PRE-CHK-46: Street zone focus: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Street zone focus: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: This camera doesn't allow manual ISO and shutter, so exposure is automatic

#### PRE-RND-46: Street zone focus: colour on the sample photos

- **Status:** Pass, 1306 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Street zone focus: 5 of 5 pictures fine (chart: change 20.0, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 192 ms; render astronaut 311 ms; render coffee 204 ms; render chelsea 157 ms; render rocket 204 ms
- **Measured:** chart change rmse 20.00; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.35; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.08; chart clip high before pct 0.063; chart clip high after pct 1.73; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 62.21; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.11; astronaut change rmse 16.67; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.45; astronaut saturation before 0.357; astronaut saturation after 0.423; astronaut warmth shift 5.49; astronaut clip high before pct 0.861; astronaut clip high after pct 2.73; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.856; coffee change rmse 19.82; coffee mean luma before 98.31; coffee mean luma after 85.91; coffee contrast before 58.28; coffee contrast after 67.60; coffee saturation before 0.727; coffee saturation after 0.823; coffee warmth shift 3.62; coffee clip high before pct 0.270; coffee clip high after pct 7.23; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.848; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.21; rocket mean luma before 56.39; rocket mean luma after 29.61; rocket contrast before 32.30; rocket contrast after 34.20; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.28; rocket clip high before pct 0.298; rocket clip high after pct 0.772; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.58; speed mp per s 0.852
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** 7.0% more of the picture reaches full brightness in one colour channel
- **Remark:** Look Rich contrast, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-46_results.png

#### PRE-CHK-47: Backlit portrait: settings work on this phone

- **Status:** Pass, 6 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Backlit portrait: works, with 1 adjustment for this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 1
- **Remark:** This phone adjusts: 3x is outside this camera's range, so 1x is used

#### PRE-RND-47: Backlit portrait: colour on the sample photos

- **Status:** Pass, 302 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Backlit portrait: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-47_results.png

#### PRE-CHK-48: Snow & beach: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Snow & beach: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-48: Snow & beach: colour on the sample photos

- **Status:** Pass, 285 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Snow & beach: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Natural, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-48_results.png

#### PRE-CHK-49: Smart photo: settings work on this phone

- **Status:** Pass, 5 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Smart photo: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-49: Smart photo: colour on the sample photos

- **Status:** Pass, 272 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Smart photo: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-49_results.png

#### PRE-CHK-50: Night stack: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** Night stack: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-50: Night stack: colour on the sample photos

- **Status:** Pass, 277 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** Night stack: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-50_results.png

#### PRE-CHK-51: HDR merge: settings work on this phone

- **Status:** Pass, 4 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Read the preset's settings 2. Check them against each other (format, extension, merge, video) 3. Check them against this phone's camera (lenses, zoom, extensions, video sizes)
- **Expected:** No conflicts; anything the phone cannot do is adjusted, not blocked
- **Actual:** HDR merge: every setting works on this phone
- **Timings:** check 0 ms
- **Measured:** conflicts 0; adjustments 0

#### PRE-RND-51: HDR merge: colour on the sample photos

- **Status:** Pass, 273 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object) 2. Measure brightness, contrast, colour, clipping and skin tones against the originals 3. Time the render
- **Expected:** A natural result: no crushed blacks or blown highlights, skin tones stay skin tones
- **Actual:** HDR merge: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** No colour grade: the preset keeps the camera's own colours
- **Remark:** Look Original, filter strength 100%, skin protection on
- **Pictures:** images/PRE-RND-51_results.png

### Looks

#### LOOK-01: Look Natural

- **Status:** Pass, 300 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Natural; about The phone's own tone and colour, nothing added
- **Steps:** 1. Apply Natural the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Natural changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Natural: 5 of 5 pictures fine (chart: change 0.0, brightness 125 to 125, contrast 74 to 74, saturation 0.18 to 0.18)
- **Timings:** render chart 0 ms; render astronaut 0 ms; render coffee 0 ms; render chelsea 0 ms; render rocket 0 ms
- **Measured:** chart change rmse 0; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 73.52; chart saturation before 0.183; chart saturation after 0.183; chart warmth shift 0; chart clip high before pct 0.063; chart clip high after pct 0.063; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 100; chart shadow detail kept pct 100; chart ramp step before 1.00; chart ramp step after 1.00; chart skin hue drift deg 0; astronaut change rmse 0; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 75.37; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 0; astronaut clip high before pct 0.861; astronaut clip high after pct 0.861; astronaut clip low before pct 12.36; astronaut clip low after pct 12.36; astronaut skin hue drift deg 0; coffee change rmse 0; coffee mean luma before 98.31; coffee mean luma after 98.31; coffee contrast before 58.28; coffee contrast after 58.28; coffee saturation before 0.727; coffee saturation after 0.727; coffee warmth shift 0; coffee clip high before pct 0.270; coffee clip high after pct 0.270; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0; chelsea change rmse 0; chelsea mean luma before 117; chelsea mean luma after 117; chelsea contrast before 32.14; chelsea contrast after 32.14; chelsea saturation before 0.432; chelsea saturation after 0.432; chelsea warmth shift 0; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0; rocket change rmse 0; rocket mean luma before 56.39; rocket mean luma after 56.39; rocket contrast before 32.30; rocket contrast after 32.30; rocket saturation before 0.623; rocket saturation after 0.623; rocket warmth shift 0; rocket clip high before pct 0.298; rocket clip high after pct 0.298; rocket clip low before pct 0.090; rocket clip low after pct 0.090; rocket skin hue drift deg 0; speed mp per s 747
- **Remark:** This look is meant to leave the colours as they are
- **Pictures:** images/LOOK-01_results.png

#### LOOK-02: Look Rich contrast

- **Status:** Pass, 1375 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Rich contrast; about Deep contrast, dense rich colour, blues and greens with weight; skin stays natural
- **Steps:** 1. Apply Rich contrast the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Rich contrast changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Rich contrast: 5 of 5 pictures fine (chart: change 20.0, brightness 125 to 116, contrast 74 to 84, saturation 0.18 to 0.30)
- **Timings:** render chart 216 ms; render astronaut 320 ms; render coffee 205 ms; render chelsea 174 ms; render rocket 212 ms
- **Measured:** chart change rmse 20.00; chart mean luma before 125; chart mean luma after 116; chart contrast before 73.52; chart contrast after 84.35; chart saturation before 0.183; chart saturation after 0.297; chart warmth shift 2.08; chart clip high before pct 0.063; chart clip high after pct 1.73; chart clip low before pct 0.095; chart clip low after pct 0.173; chart highlight detail kept pct 62.21; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.84; chart skin hue drift deg 1.11; astronaut change rmse 16.67; astronaut mean luma before 113; astronaut mean luma after 110; astronaut contrast before 75.37; astronaut contrast after 85.45; astronaut saturation before 0.357; astronaut saturation after 0.423; astronaut warmth shift 5.49; astronaut clip high before pct 0.861; astronaut clip high after pct 2.73; astronaut clip low before pct 12.36; astronaut clip low after pct 13.29; astronaut skin hue drift deg 0.856; coffee change rmse 19.82; coffee mean luma before 98.31; coffee mean luma after 85.91; coffee contrast before 58.28; coffee contrast after 67.60; coffee saturation before 0.727; coffee saturation after 0.823; coffee warmth shift 3.62; coffee clip high before pct 0.270; coffee clip high after pct 7.23; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.848; chelsea change rmse 17.47; chelsea mean luma before 117; chelsea mean luma after 104; chelsea contrast before 32.14; chelsea contrast after 42.27; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 7.18; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.08; rocket change rmse 31.21; rocket mean luma before 56.39; rocket mean luma after 29.61; rocket contrast before 32.30; rocket contrast after 34.20; rocket saturation before 0.623; rocket saturation after 0.847; rocket warmth shift 9.28; rocket clip high before pct 0.298; rocket clip high after pct 0.772; rocket clip low before pct 0.090; rocket clip low after pct 0.200; rocket skin hue drift deg 3.58; speed mp per s 0.820
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** 7.0% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-02_results.png

#### LOOK-03: Look Bright & airy

- **Status:** Warning, 1319 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Bright & airy; about Light and airy: lifted midtones, soft cool-clean colour, quiet greens
- **Steps:** 1. Apply Bright & airy the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Bright & airy changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Bright & airy: 3 of 5 pictures fine (chart: change 31.4, brightness 125 to 151, contrast 74 to 75, saturation 0.18 to 0.18)
- **Timings:** render chart 182 ms; render astronaut 313 ms; render coffee 205 ms; render chelsea 158 ms; render rocket 204 ms
- **Measured:** chart change rmse 31.41; chart mean luma before 125; chart mean luma after 151; chart contrast before 73.52; chart contrast after 75.37; chart saturation before 0.183; chart saturation after 0.184; chart warmth shift -5.39; chart clip high before pct 0.063; chart clip high after pct 1.65; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 46.70; chart shadow detail kept pct 111; chart ramp step before 1.00; chart ramp step after 1.83; chart skin hue drift deg 1.98; astronaut change rmse 27.72; astronaut mean luma before 113; astronaut mean luma after 139; astronaut contrast before 75.37; astronaut contrast after 80.57; astronaut saturation before 0.357; astronaut saturation after 0.297; astronaut warmth shift 0.427; astronaut clip high before pct 0.861; astronaut clip high after pct 13.04; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.35; coffee change rmse 32.96; coffee mean luma before 98.31; coffee mean luma after 130; coffee contrast before 58.28; coffee contrast after 63.85; coffee saturation before 0.727; coffee saturation after 0.617; coffee warmth shift 6.07; coffee clip high before pct 0.270; coffee clip high after pct 15.36; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.77; chelsea change rmse 34.92; chelsea mean luma before 117; chelsea mean luma after 153; chelsea contrast before 32.14; chelsea contrast after 35.12; chelsea saturation before 0.432; chelsea saturation after 0.380; chelsea warmth shift 8.29; chelsea clip high before pct 0; chelsea clip high after pct 0.007; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.77; rocket change rmse 30.75; rocket mean luma before 56.39; rocket mean luma after 86.56; rocket contrast before 32.30; rocket contrast after 36.90; rocket saturation before 0.623; rocket saturation after 0.559; rocket warmth shift -14.32; rocket clip high before pct 0.298; rocket clip high after pct 1.29; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.765; speed mp per s 0.848
- **Problem:** astronaut: 12.2% more of the picture is blown to white
- **Problem:** coffee: 15.1% more of the picture is blown to white
- **Remark:** Highlights are compressed (47% of their detail kept)
- **Pictures:** images/LOOK-03_results.png

#### LOOK-04: Look Warm film

- **Status:** Pass, 2373 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Warm film; about Warm portrait film: creamy highlights, soft faded blacks, olive greens, fine grain
- **Steps:** 1. Apply Warm film the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Warm film changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Warm film: 5 of 5 pictures fine (chart: change 18.9, brightness 125 to 129, contrast 74 to 68, saturation 0.18 to 0.25)
- **Timings:** render chart 324 ms; render astronaut 623 ms; render coffee 418 ms; render chelsea 319 ms; render rocket 414 ms
- **Measured:** chart change rmse 18.85; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 68.16; chart saturation before 0.183; chart saturation after 0.254; chart warmth shift 21.98; chart clip high before pct 0.063; chart clip high after pct 0.124; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 79.98; chart shadow detail kept pct 78.79; chart ramp step before 1.00; chart ramp step after 2.53; chart skin hue drift deg 1.62; astronaut change rmse 13.97; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 69.90; astronaut saturation before 0.357; astronaut saturation after 0.383; astronaut warmth shift 13.70; astronaut clip high before pct 0.861; astronaut clip high after pct 1.20; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.49; coffee change rmse 13.40; coffee mean luma before 98.31; coffee mean luma after 111; coffee contrast before 58.28; coffee contrast after 54.63; coffee saturation before 0.727; coffee saturation after 0.681; coffee warmth shift 7.00; coffee clip high before pct 0.270; coffee clip high after pct 1.51; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.504; chelsea change rmse 11.81; chelsea mean luma before 117; chelsea mean luma after 128; chelsea contrast before 32.14; chelsea contrast after 31.30; chelsea saturation before 0.432; chelsea saturation after 0.434; chelsea warmth shift 8.24; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.06; rocket change rmse 9.66; rocket mean luma before 56.39; rocket mean luma after 66.48; rocket contrast before 32.30; rocket contrast after 30.64; rocket saturation before 0.623; rocket saturation after 0.572; rocket warmth shift 3.66; rocket clip high before pct 0.298; rocket clip high after pct 0.379; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.51; speed mp per s 0.421
- **Pictures:** images/LOOK-04_results.png

#### LOOK-05: Look Cool

- **Status:** Pass, 1316 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Cool; about Crisp and cool: blue-steel shadows, clean whites, calm warm tones
- **Steps:** 1. Apply Cool the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Cool changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Cool: 5 of 5 pictures fine (chart: change 19.7, brightness 125 to 122, contrast 74 to 80, saturation 0.18 to 0.37)
- **Timings:** render chart 188 ms; render astronaut 318 ms; render coffee 202 ms; render chelsea 158 ms; render rocket 204 ms
- **Measured:** chart change rmse 19.70; chart mean luma before 125; chart mean luma after 122; chart contrast before 73.52; chart contrast after 79.98; chart saturation before 0.183; chart saturation after 0.374; chart warmth shift -33.01; chart clip high before pct 0.063; chart clip high after pct 0.794; chart clip low before pct 0.095; chart clip low after pct 0.114; chart highlight detail kept pct 69.34; chart shadow detail kept pct 58.84; chart ramp step before 1.00; chart ramp step after 1.71; chart skin hue drift deg 1.25; astronaut change rmse 14.31; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 82.11; astronaut saturation before 0.357; astronaut saturation after 0.360; astronaut warmth shift -19.30; astronaut clip high before pct 0.861; astronaut clip high after pct 1.97; astronaut clip low before pct 12.36; astronaut clip low after pct 13.00; astronaut skin hue drift deg 1.73; coffee change rmse 14.73; coffee mean luma before 98.31; coffee mean luma after 92.87; coffee contrast before 58.28; coffee contrast after 65.48; coffee saturation before 0.727; coffee saturation after 0.696; coffee warmth shift -21.60; coffee clip high before pct 0.270; coffee clip high after pct 0.483; coffee clip low before pct 0; coffee clip low after pct 0.002; coffee skin hue drift deg 2.10; chelsea change rmse 11.63; chelsea mean luma before 117; chelsea mean luma after 113; chelsea contrast before 32.14; chelsea contrast after 40.73; chelsea saturation before 0.432; chelsea saturation after 0.402; chelsea warmth shift -12.47; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.78; rocket change rmse 23.24; rocket mean luma before 56.39; rocket mean luma after 38.08; rocket contrast before 32.30; rocket contrast after 34.26; rocket saturation before 0.623; rocket saturation after 0.864; rocket warmth shift -8.01; rocket clip high before pct 0.298; rocket clip high after pct 0.061; rocket clip low before pct 0.090; rocket clip low after pct 0.152; rocket skin hue drift deg 3.15; speed mp per s 0.847
- **Remark:** Shadows are compressed (59% of their detail kept)
- **Pictures:** images/LOOK-05_results.png

#### LOOK-06: Look Matte fade

- **Status:** Pass, 2397 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Matte fade; about Faded matte film: milky blacks, soft whites, muted earthy colour
- **Steps:** 1. Apply Matte fade the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Matte fade changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Matte fade: 5 of 5 pictures fine (chart: change 23.2, brightness 125 to 129, contrast 74 to 56, saturation 0.18 to 0.22)
- **Timings:** render chart 321 ms; render astronaut 618 ms; render coffee 469 ms; render chelsea 315 ms; render rocket 413 ms
- **Measured:** chart change rmse 23.25; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 55.70; chart saturation before 0.183; chart saturation after 0.216; chart warmth shift -0.410; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 70.00; chart shadow detail kept pct 61.86; chart ramp step before 1.00; chart ramp step after 1.60; chart skin hue drift deg 1.16; astronaut change rmse 22.66; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 55.72; astronaut saturation before 0.357; astronaut saturation after 0.315; astronaut warmth shift -7.50; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.50; coffee change rmse 20.68; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 43.26; coffee saturation before 0.727; coffee saturation after 0.553; coffee warmth shift -19.02; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.028; chelsea change rmse 9.39; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 24.99; chelsea saturation before 0.432; chelsea saturation after 0.364; chelsea warmth shift -8.82; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.29; rocket change rmse 19.99; rocket mean luma before 56.39; rocket mean luma after 75.53; rocket contrast before 32.30; rocket contrast after 23.40; rocket saturation before 0.623; rocket saturation after 0.509; rocket warmth shift -1.79; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.77; speed mp per s 0.411
- **Pictures:** images/LOOK-06_results.png

#### LOOK-07: Look Teal & orange

- **Status:** Pass, 1315 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Teal & orange; about Cinematic teal shadows and amber highlights, skin kept natural
- **Steps:** 1. Apply Teal & orange the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Teal & orange changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Teal & orange: 5 of 5 pictures fine (chart: change 21.3, brightness 125 to 122, contrast 74 to 79, saturation 0.18 to 0.34)
- **Timings:** render chart 180 ms; render astronaut 320 ms; render coffee 211 ms; render chelsea 157 ms; render rocket 206 ms
- **Measured:** chart change rmse 21.30; chart mean luma before 125; chart mean luma after 122; chart contrast before 73.52; chart contrast after 79.35; chart saturation before 0.183; chart saturation after 0.342; chart warmth shift -7.55; chart clip high before pct 0.063; chart clip high after pct 3.68; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 67.62; chart shadow detail kept pct 57.70; chart ramp step before 1.00; chart ramp step after 1.65; chart skin hue drift deg 0.578; astronaut change rmse 14.39; astronaut mean luma before 113; astronaut mean luma after 116; astronaut contrast before 75.37; astronaut contrast after 81.20; astronaut saturation before 0.357; astronaut saturation after 0.418; astronaut warmth shift 10.05; astronaut clip high before pct 0.861; astronaut clip high after pct 3.54; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.93; coffee change rmse 13.05; coffee mean luma before 98.31; coffee mean luma after 98.80; coffee contrast before 58.28; coffee contrast after 64.83; coffee saturation before 0.727; coffee saturation after 0.762; coffee warmth shift 3.27; coffee clip high before pct 0.270; coffee clip high after pct 6.51; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.25; chelsea change rmse 9.82; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 40.01; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 3.64; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.02; rocket change rmse 31.00; rocket mean luma before 56.39; rocket mean luma after 36.09; rocket contrast before 32.30; rocket contrast after 34.57; rocket saturation before 0.623; rocket saturation after 0.872; rocket warmth shift 8.42; rocket clip high before pct 0.298; rocket clip high after pct 0.737; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.18; speed mp per s 0.835
- **Remark:** 4.0% more of the picture reaches full brightness in one colour channel
- **Remark:** Shadows are compressed (58% of their detail kept)
- **Remark:** 6.2% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-07_results.png

#### LOOK-08: Look Night tungsten

- **Status:** Pass, 1322 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Night tungsten; about Night city: deep blue shadows, glowing warm lights, rich neon
- **Steps:** 1. Apply Night tungsten the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Night tungsten changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Night tungsten: 5 of 5 pictures fine (chart: change 23.1, brightness 125 to 110, contrast 74 to 78, saturation 0.18 to 0.40)
- **Timings:** render chart 175 ms; render astronaut 312 ms; render coffee 204 ms; render chelsea 167 ms; render rocket 215 ms
- **Measured:** chart change rmse 23.12; chart mean luma before 125; chart mean luma after 110; chart contrast before 73.52; chart contrast after 78.00; chart saturation before 0.183; chart saturation after 0.398; chart warmth shift -27.01; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.153; chart highlight detail kept pct 84.50; chart shadow detail kept pct 51.28; chart ramp step before 1.00; chart ramp step after 1.62; chart skin hue drift deg 1.78; astronaut change rmse 14.50; astronaut mean luma before 113; astronaut mean luma after 103; astronaut contrast before 75.37; astronaut contrast after 78.12; astronaut saturation before 0.357; astronaut saturation after 0.382; astronaut warmth shift -11.52; astronaut clip high before pct 0.861; astronaut clip high after pct 0.008; astronaut clip low before pct 12.36; astronaut clip low after pct 13.16; astronaut skin hue drift deg 3.20; coffee change rmse 18.11; coffee mean luma before 98.31; coffee mean luma after 84.24; coffee contrast before 58.28; coffee contrast after 63.69; coffee saturation before 0.727; coffee saturation after 0.758; coffee warmth shift -10.26; coffee clip high before pct 0.270; coffee clip high after pct 0.420; coffee clip low before pct 0; coffee clip low after pct 0.001; coffee skin hue drift deg 0.964; chelsea change rmse 15.09; chelsea mean luma before 117; chelsea mean luma after 103; chelsea contrast before 32.14; chelsea contrast after 36.87; chelsea saturation before 0.432; chelsea saturation after 0.420; chelsea warmth shift -10.75; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 3.85; rocket change rmse 28.93; rocket mean luma before 56.39; rocket mean luma after 31.47; rocket contrast before 32.30; rocket contrast after 32.01; rocket saturation before 0.623; rocket saturation after 0.886; rocket warmth shift -1.52; rocket clip high before pct 0.298; rocket clip high after pct 0.394; rocket clip low before pct 0.090; rocket clip low after pct 0.168; rocket skin hue drift deg 7.18; speed mp per s 0.831
- **Remark:** Shadows are compressed (51% of their detail kept)
- **Pictures:** images/LOOK-08_results.png

#### LOOK-09: Look Golden hour

- **Status:** Warning, 1358 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Golden hour; about Golden hour: warm low sun, amber highlights, warm greens, no orange skin
- **Steps:** 1. Apply Golden hour the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Golden hour changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Golden hour: 3 of 5 pictures fine (chart: change 23.9, brightness 125 to 135, contrast 74 to 75, saturation 0.18 to 0.35)
- **Timings:** render chart 185 ms; render astronaut 318 ms; render coffee 203 ms; render chelsea 159 ms; render rocket 213 ms
- **Measured:** chart change rmse 23.85; chart mean luma before 125; chart mean luma after 135; chart contrast before 73.52; chart contrast after 75.17; chart saturation before 0.183; chart saturation after 0.352; chart warmth shift 36.54; chart clip high before pct 0.063; chart clip high after pct 13.86; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 68.53; chart shadow detail kept pct 98.76; chart ramp step before 1.00; chart ramp step after 1.51; chart skin hue drift deg 0.946; astronaut change rmse 17.99; astronaut mean luma before 113; astronaut mean luma after 127; astronaut contrast before 75.37; astronaut contrast after 79.88; astronaut saturation before 0.357; astronaut saturation after 0.421; astronaut warmth shift 21.50; astronaut clip high before pct 0.861; astronaut clip high after pct 12.48; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.93; coffee change rmse 20.36; coffee mean luma before 98.31; coffee mean luma after 115; coffee contrast before 58.28; coffee contrast after 63.24; coffee saturation before 0.727; coffee saturation after 0.741; coffee warmth shift 21.83; coffee clip high before pct 0.270; coffee clip high after pct 10.67; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.114; chelsea change rmse 20.89; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 35.32; chelsea saturation before 0.432; chelsea saturation after 0.455; chelsea warmth shift 16.47; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.33; rocket change rmse 12.54; rocket mean luma before 56.39; rocket mean luma after 63.60; rocket contrast before 32.30; rocket contrast after 34.96; rocket saturation before 0.623; rocket saturation after 0.428; rocket warmth shift 22.44; rocket clip high before pct 0.298; rocket clip high after pct 1.07; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.324; speed mp per s 0.836
- **Problem:** astronaut: 11.6% more of the picture is blown to white
- **Problem:** coffee: 10.4% more of the picture is blown to white
- **Remark:** 5.9% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-09_results.png

#### LOOK-10: Look Flat

- **Status:** Pass, 1352 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Flat; about Flat base: low contrast and colour for grading later (PresetCam's own curve, not a camera Log profile)
- **Steps:** 1. Apply Flat the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Flat changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Flat: 5 of 5 pictures fine (chart: change 22.2, brightness 125 to 125, contrast 74 to 53, saturation 0.18 to 0.14)
- **Timings:** render chart 202 ms; render astronaut 308 ms; render coffee 212 ms; render chelsea 162 ms; render rocket 212 ms
- **Measured:** chart change rmse 22.22; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 52.90; chart saturation before 0.183; chart saturation after 0.136; chart warmth shift -3.32; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.63; chart shadow detail kept pct 80.21; chart ramp step before 1.00; chart ramp step after 0.966; chart skin hue drift deg 0.239; astronaut change rmse 23.68; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 53.84; astronaut saturation before 0.357; astronaut saturation after 0.240; astronaut warmth shift -12.73; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.104; coffee change rmse 24.20; coffee mean luma before 98.31; coffee mean luma after 108; coffee contrast before 58.28; coffee contrast after 41.19; coffee saturation before 0.727; coffee saturation after 0.515; coffee warmth shift -30.31; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.429; chelsea change rmse 12.97; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 22.57; chelsea saturation before 0.432; chelsea saturation after 0.315; chelsea warmth shift -16.98; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.281; rocket change rmse 21.92; rocket mean luma before 56.39; rocket mean luma after 76.44; rocket contrast before 32.30; rocket contrast after 23.51; rocket saturation before 0.623; rocket saturation after 0.409; rocket warmth shift 7.54; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.175; speed mp per s 0.835
- **Pictures:** images/LOOK-10_results.png

#### LOOK-11: Look Fresh food

- **Status:** Warning, 1327 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Fresh food; about Appetising: warm, juicy reds, oranges and greens, clean contrast
- **Steps:** 1. Apply Fresh food the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Fresh food changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Fresh food: 3 of 5 pictures fine (chart: change 20.3, brightness 125 to 135, contrast 74 to 80, saturation 0.18 to 0.29)
- **Timings:** render chart 175 ms; render astronaut 329 ms; render coffee 208 ms; render chelsea 161 ms; render rocket 205 ms
- **Measured:** chart change rmse 20.30; chart mean luma before 125; chart mean luma after 135; chart contrast before 73.52; chart contrast after 79.67; chart saturation before 0.183; chart saturation after 0.294; chart warmth shift 19.74; chart clip high before pct 0.063; chart clip high after pct 9.72; chart clip low before pct 0.095; chart clip low after pct 0.095; chart highlight detail kept pct 59.19; chart shadow detail kept pct 87.03; chart ramp step before 1.00; chart ramp step after 1.70; chart skin hue drift deg 1.10; astronaut change rmse 18.98; astronaut mean luma before 113; astronaut mean luma after 127; astronaut contrast before 75.37; astronaut contrast after 83.89; astronaut saturation before 0.357; astronaut saturation after 0.394; astronaut warmth shift 12.22; astronaut clip high before pct 0.861; astronaut clip high after pct 13.46; astronaut clip low before pct 12.36; astronaut clip low after pct 12.08; astronaut skin hue drift deg 0.914; coffee change rmse 22.94; coffee mean luma before 98.31; coffee mean luma after 116; coffee contrast before 58.28; coffee contrast after 67.15; coffee saturation before 0.727; coffee saturation after 0.745; coffee warmth shift 19.48; coffee clip high before pct 0.270; coffee clip high after pct 13.97; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.362; chelsea change rmse 23.96; chelsea mean luma before 117; chelsea mean luma after 140; chelsea contrast before 32.14; chelsea contrast after 37.77; chelsea saturation before 0.432; chelsea saturation after 0.453; chelsea warmth shift 16.14; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.30; rocket change rmse 9.17; rocket mean luma before 56.39; rocket mean luma after 56.81; rocket contrast before 32.30; rocket contrast after 38.60; rocket saturation before 0.623; rocket saturation after 0.679; rocket warmth shift -3.44; rocket clip high before pct 0.298; rocket clip high after pct 1.34; rocket clip low before pct 0.090; rocket clip low after pct 0.074; rocket skin hue drift deg 0.105; speed mp per s 0.827
- **Problem:** astronaut: 12.6% more of the picture is blown to white
- **Problem:** coffee: 13.7% more of the picture is blown to white
- **Remark:** 5.6% more of the picture reaches full brightness in one colour channel
- **Remark:** Highlights are compressed (59% of their detail kept)
- **Pictures:** images/LOOK-11_results.png

#### LOOK-12: Look Soft pastel

- **Status:** Pass, 1367 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Soft pastel; about Soft pastel: airy lifted tones, minty greens, gentle pink highlights
- **Steps:** 1. Apply Soft pastel the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Soft pastel changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Soft pastel: 5 of 5 pictures fine (chart: change 31.2, brightness 125 to 147, contrast 74 to 68, saturation 0.18 to 0.18)
- **Timings:** render chart 211 ms; render astronaut 329 ms; render coffee 210 ms; render chelsea 159 ms; render rocket 210 ms
- **Measured:** chart change rmse 31.20; chart mean luma before 125; chart mean luma after 147; chart contrast before 73.52; chart contrast after 67.81; chart saturation before 0.183; chart saturation after 0.176; chart warmth shift -1.90; chart clip high before pct 0.063; chart clip high after pct 3.26; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 48.43; chart shadow detail kept pct 79.44; chart ramp step before 1.00; chart ramp step after 1.77; chart skin hue drift deg 2.09; astronaut change rmse 26.22; astronaut mean luma before 113; astronaut mean luma after 137; astronaut contrast before 75.37; astronaut contrast after 70.96; astronaut saturation before 0.357; astronaut saturation after 0.283; astronaut warmth shift -3.38; astronaut clip high before pct 0.861; astronaut clip high after pct 2.08; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.18; coffee change rmse 32.61; coffee mean luma before 98.31; coffee mean luma after 128; coffee contrast before 58.28; coffee contrast after 56.11; coffee saturation before 0.727; coffee saturation after 0.516; coffee warmth shift -15.53; coffee clip high before pct 0.270; coffee clip high after pct 6.49; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 2.22; chelsea change rmse 29.72; chelsea mean luma before 117; chelsea mean luma after 146; chelsea contrast before 32.14; chelsea contrast after 31.05; chelsea saturation before 0.432; chelsea saturation after 0.328; chelsea warmth shift -4.48; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 2.02; rocket change rmse 33.18; rocket mean luma before 56.39; rocket mean luma after 89.53; rocket contrast before 32.30; rocket contrast after 31.59; rocket saturation before 0.623; rocket saturation after 0.447; rocket warmth shift -2.46; rocket clip high before pct 0.298; rocket clip high after pct 0.766; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 4.45; speed mp per s 0.822
- **Remark:** 3.5% more of the picture reaches full brightness in one colour channel
- **Remark:** Highlights are compressed (48% of their detail kept)
- **Remark:** 6.2% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-12_results.png

#### LOOK-13: Look Tungsten cinema

- **Status:** Pass, 2380 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Tungsten cinema; about Cinema tungsten: cool blue balance, warm highlights, lifted blacks, grain
- **Steps:** 1. Apply Tungsten cinema the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Tungsten cinema changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Tungsten cinema: 5 of 5 pictures fine (chart: change 20.6, brightness 125 to 120, contrast 74 to 70, saturation 0.18 to 0.45)
- **Timings:** render chart 328 ms; render astronaut 627 ms; render coffee 412 ms; render chelsea 325 ms; render rocket 409 ms
- **Measured:** chart change rmse 20.64; chart mean luma before 125; chart mean luma after 120; chart contrast before 73.52; chart contrast after 70.01; chart saturation before 0.183; chart saturation after 0.448; chart warmth shift -28.74; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 76.87; chart shadow detail kept pct 59.05; chart ramp step before 1.00; chart ramp step after 2.70; chart skin hue drift deg 0.912; astronaut change rmse 13.06; astronaut mean luma before 113; astronaut mean luma after 112; astronaut contrast before 75.37; astronaut contrast after 70.72; astronaut saturation before 0.357; astronaut saturation after 0.411; astronaut warmth shift -10.21; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 2.18; coffee change rmse 12.37; coffee mean luma before 98.31; coffee mean luma after 92.91; coffee contrast before 58.28; coffee contrast after 57.04; coffee saturation before 0.727; coffee saturation after 0.670; coffee warmth shift -11.91; coffee clip high before pct 0.270; coffee clip high after pct 0.079; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 2.20; chelsea change rmse 8.32; chelsea mean luma before 117; chelsea mean luma after 112; chelsea contrast before 32.14; chelsea contrast after 34.41; chelsea saturation before 0.432; chelsea saturation after 0.400; chelsea warmth shift -9.27; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.48; rocket change rmse 20.35; rocket mean luma before 56.39; rocket mean luma after 47.46; rocket contrast before 32.30; rocket contrast after 28.91; rocket saturation before 0.623; rocket saturation after 0.889; rocket warmth shift -20.38; rocket clip high before pct 0.298; rocket clip high after pct 0.248; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 1.70; speed mp per s 0.421
- **Remark:** Shadows are compressed (59% of their detail kept)
- **Pictures:** images/LOOK-13_results.png

#### LOOK-14: Look Bleach bypass

- **Status:** Pass, 2364 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Bleach bypass; about Bleach bypass: hard contrast, silvery desaturated colour, grain
- **Steps:** 1. Apply Bleach bypass the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Bleach bypass changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Bleach bypass: 5 of 5 pictures fine (chart: change 21.5, brightness 125 to 120, contrast 74 to 81, saturation 0.18 to 0.15)
- **Timings:** render chart 328 ms; render astronaut 617 ms; render coffee 416 ms; render chelsea 337 ms; render rocket 408 ms
- **Measured:** chart change rmse 21.49; chart mean luma before 125; chart mean luma after 120; chart contrast before 73.52; chart contrast after 81.39; chart saturation before 0.183; chart saturation after 0.153; chart warmth shift -5.07; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.631; chart highlight detail kept pct 60.80; chart shadow detail kept pct 48.10; chart ramp step before 1.00; chart ramp step after 2.55; chart skin hue drift deg 1.10; astronaut change rmse 16.85; astronaut mean luma before 113; astronaut mean luma after 113; astronaut contrast before 75.37; astronaut contrast after 82.15; astronaut saturation before 0.357; astronaut saturation after 0.287; astronaut warmth shift -15.98; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 13.22; astronaut skin hue drift deg 2.55; coffee change rmse 21.31; coffee mean luma before 98.31; coffee mean luma after 94.45; coffee contrast before 58.28; coffee contrast after 64.76; coffee saturation before 0.727; coffee saturation after 0.605; coffee warmth shift -39.59; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0.008; coffee skin hue drift deg 0.356; chelsea change rmse 15.87; chelsea mean luma before 117; chelsea mean luma after 109; chelsea contrast before 32.14; chelsea contrast after 41.43; chelsea saturation before 0.432; chelsea saturation after 0.348; chelsea warmth shift -21.25; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.710; rocket change rmse 26.07; rocket mean luma before 56.39; rocket mean luma after 36.82; rocket contrast before 32.30; rocket contrast after 34.04; rocket saturation before 0.623; rocket saturation after 0.607; rocket warmth shift 18.82; rocket clip high before pct 0.298; rocket clip high after pct 0.019; rocket clip low before pct 0.090; rocket clip low after pct 0.180; rocket skin hue drift deg 0.468; speed mp per s 0.420
- **Remark:** Shadows are compressed (48% of their detail kept)
- **Pictures:** images/LOOK-14_results.png

#### LOOK-15: Look Mono red filter

- **Status:** Warning, 2282 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Mono red filter; about Black and white through a red filter: dark skies, bright skin, grain
- **Steps:** 1. Apply Mono red filter the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Mono red filter changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Mono red filter: 4 of 5 pictures fine (chart: change 37.6, brightness 125 to 125, contrast 74 to 85, saturation 0.18 to 0.00)
- **Timings:** render chart 336 ms; render astronaut 636 ms; render coffee 437 ms; render chelsea 329 ms; render rocket 422 ms
- **Measured:** chart change rmse 37.56; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 84.53; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.994; chart clip low before pct 0.095; chart clip low after pct 0.711; chart highlight detail kept pct 67.57; chart shadow detail kept pct 54.30; chart ramp step before 1.00; chart ramp step after 3.17; astronaut change rmse 52.13; astronaut mean luma before 113; astronaut mean luma after 140; astronaut contrast before 75.37; astronaut contrast after 88.30; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.758; astronaut clip low before pct 12.36; astronaut clip low after pct 12.33; coffee change rmse 77.04; coffee mean luma before 98.31; coffee mean luma after 150; coffee contrast before 58.28; coffee contrast after 70.75; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 41.45; chelsea mean luma before 117; chelsea mean luma after 144; chelsea contrast before 32.14; chelsea contrast after 41.71; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.003; rocket change rmse 41.52; rocket mean luma before 56.39; rocket mean luma after 33.14; rocket contrast before 32.30; rocket contrast after 40.53; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.038; rocket clip low before pct 0.090; rocket clip low after pct 0.333; speed mp per s 0.409
- **Problem:** coffee: Brightness jumps by 51 levels
- **Remark:** Shadows are compressed (54% of their detail kept)
- **Remark:** Black and white result: skin hue not checked
- **Pictures:** images/LOOK-15_results.png

#### LOOK-16: Look Toned mono

- **Status:** Pass, 2302 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Toned mono; about Soft black and white with warm sepia-toned shadows and grain
- **Steps:** 1. Apply Toned mono the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Toned mono changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Toned mono: 5 of 5 pictures fine (chart: change 32.3, brightness 125 to 129, contrast 74 to 70, saturation 0.18 to 0.13)
- **Timings:** render chart 311 ms; render astronaut 646 ms; render coffee 433 ms; render chelsea 331 ms; render rocket 431 ms
- **Measured:** chart change rmse 32.26; chart mean luma before 125; chart mean luma after 129; chart contrast before 73.52; chart contrast after 69.75; chart saturation before 0.183; chart saturation after 0.131; chart warmth shift -4.68; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 82.28; chart shadow detail kept pct 73.18; chart ramp step before 1.00; chart ramp step after 2.20; astronaut change rmse 33.01; astronaut mean luma before 113; astronaut mean luma after 121; astronaut contrast before 75.37; astronaut contrast after 69.70; astronaut saturation before 0.357; astronaut saturation after 0.191; astronaut warmth shift -38.61; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; coffee change rmse 48.86; coffee mean luma before 98.31; coffee mean luma after 109; coffee contrast before 58.28; coffee contrast after 53.25; coffee saturation before 0.727; coffee saturation after 0.127; coffee warmth shift -101; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; chelsea change rmse 26.26; chelsea mean luma before 117; chelsea mean luma after 120; chelsea contrast before 32.14; chelsea contrast after 31.76; chelsea saturation before 0.432; chelsea saturation after 0.044; chelsea warmth shift -57.58; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 29.16; rocket mean luma before 56.39; rocket mean luma after 61.90; rocket contrast before 32.30; rocket contrast after 29.34; rocket saturation before 0.623; rocket saturation after 0.260; rocket warmth shift 53.95; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0; speed mp per s 0.406
- **Remark:** Black and white result: skin hue not checked
- **Pictures:** images/LOOK-16_results.png

#### LOOK-17: Look Vivid pop

- **Status:** Warning, 1304 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Vivid pop; about Vivid and bright: open shadows, saturated blues and greens, skin kept natural
- **Steps:** 1. Apply Vivid pop the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Vivid pop changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Vivid pop: 3 of 5 pictures fine (chart: change 20.8, brightness 125 to 137, contrast 74 to 77, saturation 0.18 to 0.30)
- **Timings:** render chart 171 ms; render astronaut 313 ms; render coffee 205 ms; render chelsea 161 ms; render rocket 203 ms
- **Measured:** chart change rmse 20.80; chart mean luma before 125; chart mean luma after 137; chart contrast before 73.52; chart contrast after 77.04; chart saturation before 0.183; chart saturation after 0.295; chart warmth shift -4.75; chart clip high before pct 0.063; chart clip high after pct 9.89; chart clip low before pct 0.095; chart clip low after pct 0.089; chart highlight detail kept pct 60.09; chart shadow detail kept pct 110; chart ramp step before 1.00; chart ramp step after 1.48; chart skin hue drift deg 0.124; astronaut change rmse 19.42; astronaut mean luma before 113; astronaut mean luma after 127; astronaut contrast before 75.37; astronaut contrast after 83.46; astronaut saturation before 0.357; astronaut saturation after 0.376; astronaut warmth shift 4.66; astronaut clip high before pct 0.861; astronaut clip high after pct 11.44; astronaut clip low before pct 12.36; astronaut clip low after pct 12.07; astronaut skin hue drift deg 0.827; coffee change rmse 18.19; coffee mean luma before 98.31; coffee mean luma after 112; coffee contrast before 58.28; coffee contrast after 64.72; coffee saturation before 0.727; coffee saturation after 0.748; coffee warmth shift 21.04; coffee clip high before pct 0.270; coffee clip high after pct 9.01; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.426; chelsea change rmse 20.94; chelsea mean luma before 117; chelsea mean luma after 137; chelsea contrast before 32.14; chelsea contrast after 36.83; chelsea saturation before 0.432; chelsea saturation after 0.449; chelsea warmth shift 13.76; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.677; rocket change rmse 18.18; rocket mean luma before 56.39; rocket mean luma after 55.57; rocket contrast before 32.30; rocket contrast after 37.32; rocket saturation before 0.623; rocket saturation after 0.834; rocket warmth shift -26.10; rocket clip high before pct 0.298; rocket clip high after pct 0.906; rocket clip low before pct 0.090; rocket clip low after pct 0.079; rocket skin hue drift deg 1.05; speed mp per s 0.847
- **Problem:** astronaut: 10.6% more of the picture is blown to white
- **Problem:** coffee: 8.7% more of the picture is blown to white
- **Remark:** 7.3% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-17_results.png

#### LOOK-18: Look True tone

- **Status:** Warning, 1305 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look True tone; about Warm, rich colour with real contrast, like a classic colour negative
- **Steps:** 1. Apply True tone the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** True tone changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** True tone: 4 of 5 pictures fine (chart: change 19.9, brightness 125 to 121, contrast 74 to 83, saturation 0.18 to 0.32)
- **Timings:** render chart 169 ms; render astronaut 323 ms; render coffee 213 ms; render chelsea 157 ms; render rocket 205 ms
- **Measured:** chart change rmse 19.95; chart mean luma before 125; chart mean luma after 121; chart contrast before 73.52; chart contrast after 82.80; chart saturation before 0.183; chart saturation after 0.322; chart warmth shift 22.85; chart clip high before pct 0.063; chart clip high after pct 7.28; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 63.57; chart shadow detail kept pct 49.38; chart ramp step before 1.00; chart ramp step after 1.67; chart skin hue drift deg 0.514; astronaut change rmse 15.84; astronaut mean luma before 113; astronaut mean luma after 115; astronaut contrast before 75.37; astronaut contrast after 84.29; astronaut saturation before 0.357; astronaut saturation after 0.435; astronaut warmth shift 13.58; astronaut clip high before pct 0.861; astronaut clip high after pct 6.19; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 1.14; coffee change rmse 15.53; coffee mean luma before 98.31; coffee mean luma after 95.96; coffee contrast before 58.28; coffee contrast after 67.16; coffee saturation before 0.727; coffee saturation after 0.808; coffee warmth shift 9.11; coffee clip high before pct 0.270; coffee clip high after pct 8.69; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.494; chelsea change rmse 13.08; chelsea mean luma before 117; chelsea mean luma after 114; chelsea contrast before 32.14; chelsea contrast after 42.46; chelsea saturation before 0.432; chelsea saturation after 0.531; chelsea warmth shift 12.78; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.955; rocket change rmse 26.32; rocket mean luma before 56.39; rocket mean luma after 35.53; rocket contrast before 32.30; rocket contrast after 35.21; rocket saturation before 0.623; rocket saturation after 0.806; rocket warmth shift 9.19; rocket clip high before pct 0.298; rocket clip high after pct 0.925; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.084; speed mp per s 0.831
- **Problem:** coffee: 8.4% more of the picture is blown to white
- **Remark:** 4.5% more of the picture reaches full brightness in one colour channel
- **Remark:** Shadows are compressed (49% of their detail kept)
- **Remark:** 5.3% more of the picture reaches full brightness in one colour channel
- **Pictures:** images/LOOK-18_results.png

#### LOOK-19: Look Soft glow

- **Status:** Warning, 1311 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** look Soft glow; about Flattering for faces: soft low contrast, warm rosy glow, gentle colour
- **Steps:** 1. Apply Soft glow the way the editor's Looks strip does 2. Measure the change on the test chart and the sample photos 3. Check clipping, banding on the smooth ramp and skin tones
- **Expected:** Soft glow changes the photo visibly and naturally: no banding, clipping or skin hue shift
- **Actual:** Soft glow: 3 of 5 pictures fine (chart: change 22.0, brightness 125 to 140, contrast 74 to 71, saturation 0.18 to 0.21)
- **Timings:** render chart 172 ms; render astronaut 312 ms; render coffee 205 ms; render chelsea 158 ms; render rocket 214 ms
- **Measured:** chart change rmse 21.99; chart mean luma before 125; chart mean luma after 140; chart contrast before 73.52; chart contrast after 71.28; chart saturation before 0.183; chart saturation after 0.214; chart warmth shift 17.18; chart clip high before pct 0.063; chart clip high after pct 1.79; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 61.02; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 1.38; chart skin hue drift deg 0.643; astronaut change rmse 23.03; astronaut mean luma before 113; astronaut mean luma after 134; astronaut contrast before 75.37; astronaut contrast after 76.07; astronaut saturation before 0.357; astronaut saturation after 0.324; astronaut warmth shift 9.13; astronaut clip high before pct 0.861; astronaut clip high after pct 11.65; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.274; coffee change rmse 29.15; coffee mean luma before 98.31; coffee mean luma after 126; coffee contrast before 58.28; coffee contrast after 59.08; coffee saturation before 0.727; coffee saturation after 0.628; coffee warmth shift 7.09; coffee clip high before pct 0.270; coffee clip high after pct 14.04; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 1.43; chelsea change rmse 28.68; chelsea mean luma before 117; chelsea mean luma after 145; chelsea contrast before 32.14; chelsea contrast after 33.67; chelsea saturation before 0.432; chelsea saturation after 0.408; chelsea warmth shift 11.89; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.111; rocket change rmse 14.59; rocket mean luma before 56.39; rocket mean luma after 70.84; rocket contrast before 32.30; rocket contrast after 34.60; rocket saturation before 0.623; rocket saturation after 0.506; rocket warmth shift 6.44; rocket clip high before pct 0.298; rocket clip high after pct 1.10; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 0.141; speed mp per s 0.840
- **Problem:** astronaut: 10.8% more of the picture is blown to white
- **Problem:** coffee: 13.8% more of the picture is blown to white
- **Pictures:** images/LOOK-19_results.png

### Editor sliders

#### DEV-001: Light > Exposure

- **Status:** Pass, 6423 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Exposure; range -5 to 5 EV; default 0; values tried -5, 2.5, 5
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Exposure to -5, then 2.5, then 5 EV 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter overall; no banding, clipping or skin shift at half strength
- **Actual:** Exposure works: brighter overall, 20.21 at the low end to 220.10 at the high end
- **Timings:** render default 5643 ms; render low 155 ms; render mid 127 ms; render high 123 ms
- **Measured:** measure low 20.21; measure mid 190; measure high 220; rmse low vs source 119; rmse high vs source 109; mean luma source 125; mean luma mid 190; clip high mid pct 50.01; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.28; skin hue drift mid deg 1.11; gpu vs reference psnr db 95.56
- **Remark:** At the high end 73% of the picture is clipped white
- **Remark:** Tried at -5, 2.50 and 5
- **Pictures:** images/DEV-001_low_mid_high.png

#### DEV-002: Light > Contrast

- **Status:** Pass, 877 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Contrast; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Contrast to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more contrast; no banding, clipping or skin shift at half strength
- **Actual:** Contrast works: more contrast, 40.49 at the low end to 89.45 at the high end
- **Timings:** render default 185 ms; render low 120 ms; render mid 115 ms; render high 161 ms
- **Measured:** measure low 40.49; measure mid 81.38; measure high 89.45; rmse low vs source 33.20; rmse high vs source 19.65; mean luma source 125; mean luma mid 127; clip high mid pct 1.55; clip low mid pct 1.47; ramp step source 1.00; ramp step mid 1.69; skin hue drift mid deg 0.080; gpu vs reference psnr db 103
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-002_low_mid_high.png

#### DEV-003: Light > Highlights

- **Status:** Pass, 949 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Highlights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights works: brighter in its tones, 167.31 at the low end to 239.44 at the high end
- **Timings:** render default 185 ms; render low 143 ms; render mid 116 ms; render high 146 ms
- **Measured:** measure low 167; measure mid 232; measure high 239; rmse low vs source 27.70; rmse high vs source 14.49; mean luma source 125; mean luma mid 130; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.62; skin hue drift mid deg 0.112; gpu vs reference psnr db 98.57
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-003_low_mid_high.png

#### DEV-004: Light > Shadows

- **Status:** Pass, 851 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Shadows; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows works: brighter in its tones, 22.65 at the low end to 65.97 at the high end
- **Timings:** render default 188 ms; render low 117 ms; render mid 138 ms; render high 118 ms
- **Measured:** measure low 22.65; measure mid 47.62; measure high 65.97; rmse low vs source 7.80; rmse high vs source 20.24; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.002; gpu vs reference psnr db 96.35
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-004_low_mid_high.png

#### DEV-005: Light > Whites

- **Status:** Pass, 840 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Whites; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Whites to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Whites works: brighter in its tones, 184.67 at the low end to 246.07 at the high end
- **Timings:** render default 189 ms; render low 122 ms; render mid 133 ms; render high 128 ms
- **Measured:** measure low 185; measure mid 241; measure high 246; rmse low vs source 21.06; rmse high vs source 11.55; mean luma source 125; mean luma mid 129; clip high mid pct 5.05; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.62; skin hue drift mid deg 0.021; gpu vs reference psnr db 95.56
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-005_low_mid_high.png

#### DEV-006: Light > Blacks

- **Status:** Pass, 810 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Blacks; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blacks to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Blacks works: brighter in its tones, 15.83 at the low end to 48.07 at the high end
- **Timings:** render default 200 ms; render low 127 ms; render mid 123 ms; render high 113 ms
- **Measured:** measure low 15.83; measure mid 38.54; measure high 48.07; rmse low vs source 7.68; rmse high vs source 10.12; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0; ramp step source 1.00; ramp step mid 1.10; skin hue drift mid deg 0.001; gpu vs reference psnr db 98.57
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-006_low_mid_high.png

#### DEV-007: Light > Highlights

- **Status:** Pass, 848 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Highlights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights works: brighter in its tones, 199.40 at the low end to 247.04 at the high end
- **Timings:** render default 167 ms; render low 120 ms; render mid 137 ms; render high 124 ms
- **Measured:** measure low 199; measure mid 237; measure high 247; rmse low vs source 15.20; rmse high vs source 14.56; mean luma source 125; mean luma mid 129; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.79; skin hue drift mid deg 0.741; gpu vs reference psnr db 99
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-007_low_mid_high.png

#### DEV-008: Light > Lights

- **Status:** Pass, 898 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Lights; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Lights to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Lights works: brighter in its tones, 121.11 at the low end to 181.89 at the high end
- **Timings:** render default 199 ms; render low 125 ms; render mid 134 ms; render high 145 ms
- **Measured:** measure low 121; measure mid 166; measure high 182; rmse low vs source 16.12; rmse high vs source 16.98; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.86; skin hue drift mid deg 0.458; gpu vs reference psnr db 103
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-008_low_mid_high.png

#### DEV-009: Light > Darks

- **Status:** Pass, 904 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Darks; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Darks to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Darks works: brighter in its tones, 72.70 at the low end to 135.61 at the high end
- **Timings:** render default 194 ms; render low 136 ms; render mid 126 ms; render high 127 ms
- **Measured:** measure low 72.70; measure mid 119; measure high 136; rmse low vs source 19.79; rmse high vs source 20.53; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.90; skin hue drift mid deg 0.394; gpu vs reference psnr db 103
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-009_low_mid_high.png

#### DEV-010: Light > Shadows

- **Status:** Pass, 879 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Light; slider Shadows; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows works: brighter in its tones, 4.42 at the low end to 57.08 at the high end
- **Timings:** render default 200 ms; render low 122 ms; render mid 142 ms; render high 121 ms
- **Measured:** measure low 4.42; measure mid 43.44; measure high 57.08; rmse low vs source 16.18; rmse high vs source 16.76; mean luma source 125; mean luma mid 129; clip high mid pct 0.063; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 1.66; skin hue drift mid deg 2.28; gpu vs reference psnr db 103
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-010_low_mid_high.png

#### DEV-011: Light > Shadows split

- **Status:** Pass, 901 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Shadows split; range 10 to 40; default 25; values tried 10, 32.5, 40; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Shadows split to 10, then 32.5, then 40 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows split changed the chart (change 4.18)
- **Timings:** render default 187 ms; render low 132 ms; render mid 126 ms; render high 159 ms
- **Measured:** measure low 4.18; measure mid 1.64; measure high 3.53; rmse low vs source 4.18; rmse high vs source 3.53; mean luma source 124; mean luma mid 124; clip high mid pct 4.93; clip low mid pct 5.03; ramp step source 2; ramp step mid 2.10; gpu vs reference psnr db 95.56
- **Remark:** Tried at 10, 32.50 and 40
- **Pictures:** images/DEV-011_low_mid_high.png

#### DEV-012: Light > Midtones split

- **Status:** Pass, 920 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Midtones split; range 35 to 65; default 50; values tried 35, 57.5, 65; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Midtones split to 35, then 57.5, then 65 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones split changed the chart (change 8.96)
- **Timings:** render default 221 ms; render low 122 ms; render mid 144 ms; render high 140 ms
- **Measured:** measure low 8.96; measure mid 5.32; measure high 7.72; rmse low vs source 8.96; rmse high vs source 7.72; mean luma source 124; mean luma mid 121; clip high mid pct 4.93; clip low mid pct 5.07; ramp step source 2; ramp step mid 2; gpu vs reference psnr db 92.55
- **Remark:** Tried at 35, 57.50 and 65
- **Pictures:** images/DEV-012_low_mid_high.png

#### DEV-013: Light > Highlights split

- **Status:** Pass, 915 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Light; slider Highlights split; range 60 to 90; default 75; values tried 60, 82.5, 90; also set Highlights 50, Lights 30, Darks -30, Shadows -50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights 50, Lights 30, Darks -30, Shadows -50 so the slider has something to work on 3. Set Highlights split to 60, then 82.5, then 90 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights split changed the chart (change 3.77)
- **Timings:** render default 216 ms; render low 137 ms; render mid 132 ms; render high 129 ms
- **Measured:** measure low 2.80; measure mid 1.98; measure high 3.77; rmse low vs source 2.80; rmse high vs source 3.77; mean luma source 124; mean luma mid 123; clip high mid pct 5.03; clip low mid pct 5.07; ramp step source 2; ramp step mid 1.79; gpu vs reference psnr db 94.89
- **Remark:** Tried at 60, 82.50 and 90
- **Pictures:** images/DEV-013_low_mid_high.png

#### DEV-014: Colour > Temp

- **Status:** Pass, 858 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Temp; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Temp to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets warmer (more red than blue); no banding, clipping or skin shift at half strength
- **Actual:** Temp works: warmer (more red than blue), -39.77 at the low end to 48.84 at the high end
- **Timings:** render default 208 ms; render low 122 ms; render mid 129 ms; render high 134 ms
- **Measured:** measure low -39.77; measure mid 23.78; measure high 48.84; rmse low vs source 23.85; rmse high vs source 18.96; mean luma source 125; mean luma mid 125; clip high mid pct 5.07; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.20; gpu vs reference psnr db 98.57
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-014_low_mid_high.png

#### DEV-015: Colour > Tint

- **Status:** Pass, 822 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Tint; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Tint to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more magenta, less green; no banding, clipping or skin shift at half strength
- **Actual:** Tint works: more magenta, less green, -20.55 at the low end to 7.78 at the high end
- **Timings:** render default 183 ms; render low 127 ms; render mid 138 ms; render high 117 ms
- **Measured:** measure low -20.55; measure mid -1.22; measure high 7.78; rmse low vs source 11.55; rmse high vs source 9.81; mean luma source 125; mean luma mid 125; clip high mid pct 4.98; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.25; gpu vs reference psnr db 97.32
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-015_low_mid_high.png

#### DEV-016: Colour > Amount

- **Status:** Pass, 811 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Amount; range 0 to 200%; default 100; values tried 0, 150, 200
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Amount to 0, then 150, then 200% 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on; no banding, clipping or skin shift at half strength
- **Actual:** Amount made no change on the chart, which has nothing for it to work on
- **Timings:** render default 189 ms; render low 132 ms; render mid 118 ms; render high 119 ms
- **Measured:** measure low 0; measure mid 0; measure high 0; rmse low vs source 0; rmse high vs source 0; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99
- **Remark:** Expected only where there is something to fix; the chart has none
- **Remark:** Tried at 0, 150 and 200
- **Pictures:** images/DEV-016_low_mid_high.png

#### DEV-017: Colour > Red primary hue

- **Status:** Pass, 833 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Red primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Red primary hue changed the chart (change 11.05)
- **Timings:** render default 198 ms; render low 122 ms; render mid 135 ms; render high 124 ms
- **Measured:** measure low 10.95; measure mid 7.69; measure high 11.05; rmse low vs source 10.95; rmse high vs source 11.05; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-017_low_mid_high.png

#### DEV-018: Colour > Red primary saturation

- **Status:** Pass, 870 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Red primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Red primary saturation changed the chart (change 12.91)
- **Timings:** render default 219 ms; render low 133 ms; render mid 121 ms; render high 132 ms
- **Measured:** measure low 10.19; measure mid 9.35; measure high 12.91; rmse low vs source 10.19; rmse high vs source 12.91; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-018_low_mid_high.png

#### DEV-019: Colour > Green primary hue

- **Status:** Pass, 867 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Green primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Green primary hue changed the chart (change 10.91)
- **Timings:** render default 188 ms; render low 129 ms; render mid 139 ms; render high 117 ms
- **Measured:** measure low 10.89; measure mid 6.63; measure high 10.91; rmse low vs source 10.89; rmse high vs source 10.91; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 98.57
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-019_low_mid_high.png

#### DEV-020: Colour > Green primary saturation

- **Status:** Pass, 859 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Green primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Green primary saturation changed the chart (change 12.53)
- **Timings:** render default 218 ms; render low 131 ms; render mid 137 ms; render high 122 ms
- **Measured:** measure low 9.99; measure mid 8.99; measure high 12.53; rmse low vs source 9.99; rmse high vs source 12.53; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-020_low_mid_high.png

#### DEV-021: Colour > Blue primary hue

- **Status:** Pass, 823 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blue primary hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue primary hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blue primary hue changed the chart (change 10.41)
- **Timings:** render default 189 ms; render low 126 ms; render mid 144 ms; render high 124 ms
- **Measured:** measure low 10.41; measure mid 6.38; measure high 10.28; rmse low vs source 10.41; rmse high vs source 10.28; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-021_low_mid_high.png

#### DEV-022: Colour > Blue primary saturation

- **Status:** Pass, 826 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blue primary saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue primary saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blue primary saturation changed the chart (change 13.71)
- **Timings:** render default 182 ms; render low 126 ms; render mid 116 ms; render high 137 ms
- **Measured:** measure low 11.33; measure mid 9.43; measure high 13.71; rmse low vs source 11.33; rmse high vs source 13.71; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 103
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-022_low_mid_high.png

#### DEV-023: Colour > Vibrance

- **Status:** Pass, 936 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Vibrance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vibrance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colours; no banding, clipping or skin shift at half strength
- **Actual:** Vibrance works: stronger colours, 0.03 at the low end to 0.24 at the high end
- **Timings:** render default 177 ms; render low 135 ms; render mid 139 ms; render high 135 ms
- **Measured:** measure low 0.032; measure mid 0.211; measure high 0.236; rmse low vs source 26.53; rmse high vs source 9.69; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 94.31
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-023_low_mid_high.png

#### DEV-024: Colour > Saturation

- **Status:** Pass, 896 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colours; no banding, clipping or skin shift at half strength
- **Actual:** Saturation works: stronger colours, 0.00 at the low end to 0.28 at the high end
- **Timings:** render default 191 ms; render low 118 ms; render mid 152 ms; render high 127 ms
- **Measured:** measure low 0; measure mid 0.234; measure high 0.281; rmse low vs source 30.51; rmse high vs source 17.98; mean luma source 125; mean luma mid 123; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 92.93
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-024_low_mid_high.png

#### DEV-025: Colour > Red hue

- **Status:** Pass, 935 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Red hue changed the chart (change 51.97)
- **Timings:** render default 205 ms; render low 145 ms; render mid 132 ms; render high 148 ms
- **Measured:** measure low -34.43; measure mid 8.83; measure high 17.55; rmse low vs source 5.87; rmse high vs source 3.13; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 53.95
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-025_low_mid_high.png

#### DEV-026: Colour > Red saturation

- **Status:** Pass, 880 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Red saturation works: stronger colour in its band, 0.02 at the low end to 1.00 at the high end
- **Timings:** render default 197 ms; render low 139 ms; render mid 124 ms; render high 146 ms
- **Measured:** measure low 0.017; measure mid 0.940; measure high 0.996; rmse low vs source 8.99; rmse high vs source 4.89; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 49.95
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-026_low_mid_high.png

#### DEV-027: Colour > Red luminance

- **Status:** Pass, 970 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Red luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Red luminance works: brighter in its colour band, 50.31 at the low end to 146.40 at the high end
- **Timings:** render default 220 ms; render low 165 ms; render mid 146 ms; render high 151 ms
- **Measured:** measure low 50.31; measure mid 115; measure high 146; rmse low vs source 6.81; rmse high vs source 7.10; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 38.29
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-027_low_mid_high.png

#### DEV-028: Colour > Orange hue

- **Status:** Pass, 884 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Orange hue changed the chart (change 25.86)
- **Timings:** render default 199 ms; render low 129 ms; render mid 143 ms; render high 133 ms
- **Measured:** measure low -8.02; measure mid 8.83; measure high 17.84; rmse low vs source 1.96; rmse high vs source 3.82; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 54.94
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-028_low_mid_high.png

#### DEV-029: Colour > Orange saturation

- **Status:** Pass, 883 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Orange saturation works: stronger colour in its band, 0.07 at the low end to 1.00 at the high end
- **Timings:** render default 187 ms; render low 134 ms; render mid 129 ms; render high 150 ms
- **Measured:** measure low 0.067; measure mid 0.939; measure high 0.995; rmse low vs source 9.97; rmse high vs source 6.84; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.02
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-029_low_mid_high.png

#### DEV-030: Colour > Orange luminance

- **Status:** Pass, 900 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Orange luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Orange luminance works: brighter in its colour band, 104.66 at the low end to 199.31 at the high end
- **Timings:** render default 196 ms; render low 138 ms; render mid 140 ms; render high 138 ms
- **Measured:** measure low 105; measure mid 169; measure high 199; rmse low vs source 11.03; rmse high vs source 12.83; mean luma source 125; mean luma mid 126; clip high mid pct 1.71; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 46.34
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-030_low_mid_high.png

#### DEV-031: Colour > Yellow hue

- **Status:** Pass, 903 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Yellow hue changed the chart (change 47.07)
- **Timings:** render default 196 ms; render low 146 ms; render mid 134 ms; render high 127 ms
- **Measured:** measure low -22.38; measure mid 10.87; measure high 24.69; rmse low vs source 5.41; rmse high vs source 4.57; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.56
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-031_low_mid_high.png

#### DEV-032: Colour > Yellow saturation

- **Status:** Pass, 897 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 218 ms; render low 128 ms; render mid 132 ms; render high 140 ms
- **Measured:** measure low 0.002; measure mid 0.960; measure high 0.997; rmse low vs source 11.01; rmse high vs source 6.26; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.78
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-032_low_mid_high.png

#### DEV-033: Colour > Yellow luminance

- **Status:** Fail, 867 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Yellow luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow luminance went the wrong way: 140.96 at the low end, 0.00 at the high end
- **Timings:** render default 192 ms; render low 134 ms; render mid 132 ms; render high 132 ms
- **Measured:** measure low 141; measure mid 228; measure high 0; rmse low vs source 7.99; rmse high vs source 22.12; mean luma source 125; mean luma mid 126; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 18.03
- **Problem:** Expected brighter in its colour band as the value goes up, measured the opposite
- **Problem:** The phone's result differs from the reference engine (18.0 dB)
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-033_low_mid_high.png

#### DEV-034: Colour > Green hue

- **Status:** Pass, 895 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Green hue changed the chart (change 96.49)
- **Timings:** render default 206 ms; render low 143 ms; render mid 125 ms; render high 147 ms
- **Measured:** measure low -46.87; measure mid 37.51; measure high 49.62; rmse low vs source 9.18; rmse high vs source 12.74; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 42.98
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-034_low_mid_high.png

#### DEV-035: Colour > Green saturation

- **Status:** Pass, 890 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Green saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 173 ms; render low 150 ms; render mid 140 ms; render high 154 ms
- **Measured:** measure low 0.000; measure mid 0.960; measure high 0.998; rmse low vs source 15.58; rmse high vs source 11.17; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 44.91
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-035_low_mid_high.png

#### DEV-036: Colour > Green luminance

- **Status:** Pass, 884 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Green luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Green luminance works: brighter in its colour band, 115.60 at the low end to 240.25 at the high end
- **Timings:** render default 189 ms; render low 147 ms; render mid 128 ms; render high 146 ms
- **Measured:** measure low 116; measure mid 199; measure high 240; rmse low vs source 11.89; rmse high vs source 19.61; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 39.07
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-036_low_mid_high.png

#### DEV-037: Colour > Aqua hue

- **Status:** Pass, 933 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Aqua hue changed the chart (change 47.61)
- **Timings:** render default 199 ms; render low 134 ms; render mid 152 ms; render high 164 ms
- **Measured:** measure low -25.36; measure mid 10.95; measure high 22.24; rmse low vs source 4.49; rmse high vs source 4.56; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 51.05
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-037_low_mid_high.png

#### DEV-038: Colour > Aqua saturation

- **Status:** Pass, 889 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua saturation works: stronger colour in its band, 0.00 at the low end to 1.00 at the high end
- **Timings:** render default 174 ms; render low 139 ms; render mid 153 ms; render high 138 ms
- **Measured:** measure low 0; measure mid 0.960; measure high 0.998; rmse low vs source 9.43; rmse high vs source 4.27; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.43
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-038_low_mid_high.png

#### DEV-039: Colour > Aqua luminance

- **Status:** Pass, 922 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Aqua luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua luminance works: brighter in its colour band, 124.79 at the low end to 252.01 at the high end
- **Timings:** render default 206 ms; render low 132 ms; render mid 158 ms; render high 128 ms
- **Measured:** measure low 125; measure mid 211; measure high 252; rmse low vs source 6.42; rmse high vs source 13.96; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 41.01
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-039_low_mid_high.png

#### DEV-040: Colour > Blue hue

- **Status:** Pass, 896 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Blue hue changed the chart (change 54.37)
- **Timings:** render default 187 ms; render low 143 ms; render mid 138 ms; render high 136 ms
- **Measured:** measure low -31.91; measure mid 10.89; measure high 22.46; rmse low vs source 6.21; rmse high vs source 3.09; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 54.07
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-040_low_mid_high.png

#### DEV-041: Colour > Blue saturation

- **Status:** Pass, 936 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Blue saturation works: stronger colour in its band, 0.03 at the low end to 0.84 at the high end
- **Timings:** render default 238 ms; render low 138 ms; render mid 137 ms; render high 144 ms
- **Measured:** measure low 0.028; measure mid 0.818; measure high 0.839; rmse low vs source 8.05; rmse high vs source 3.74; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 52.41
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-041_low_mid_high.png

#### DEV-042: Colour > Blue luminance

- **Status:** Pass, 902 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Blue luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Blue luminance works: brighter in its colour band, 63.95 at the low end to 138.84 at the high end
- **Timings:** render default 196 ms; render low 134 ms; render mid 129 ms; render high 138 ms
- **Measured:** measure low 63.95; measure mid 116; measure high 139; rmse low vs source 4.09; rmse high vs source 5.19; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 49.45
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-042_low_mid_high.png

#### DEV-043: Colour > Purple hue

- **Status:** Pass, 906 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Purple hue changed the chart (change 32.99)
- **Timings:** render default 200 ms; render low 139 ms; render mid 149 ms; render high 131 ms
- **Measured:** measure low -14.74; measure mid 8.73; measure high 18.25; rmse low vs source 2.30; rmse high vs source 2.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 55.39
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-043_low_mid_high.png

#### DEV-044: Colour > Purple saturation

- **Status:** Pass, 929 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Purple saturation works: stronger colour in its band, 0.22 at the low end to 0.99 at the high end
- **Timings:** render default 202 ms; render low 135 ms; render mid 162 ms; render high 146 ms
- **Measured:** measure low 0.221; measure mid 0.902; measure high 0.987; rmse low vs source 6.64; rmse high vs source 4.55; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.62
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-044_low_mid_high.png

#### DEV-045: Colour > Purple luminance

- **Status:** Pass, 925 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Purple luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Purple luminance works: brighter in its colour band, 55.97 at the low end to 123.19 at the high end
- **Timings:** render default 188 ms; render low 147 ms; render mid 138 ms; render high 139 ms
- **Measured:** measure low 55.97; measure mid 104; measure high 123; rmse low vs source 3.88; rmse high vs source 4.39; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.90
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-045_low_mid_high.png

#### DEV-046: Colour > Magenta hue

- **Status:** Pass, 884 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta hue; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta hue to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets hue of its band moves; no banding, clipping or skin shift at half strength
- **Actual:** Magenta hue changed the chart (change 51.12)
- **Timings:** render default 179 ms; render low 139 ms; render mid 132 ms; render high 146 ms
- **Measured:** measure low -22.63; measure mid 14.71; measure high 28.48; rmse low vs source 3.17; rmse high vs source 5.66; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.69
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-046_low_mid_high.png

#### DEV-047: Colour > Magenta saturation

- **Status:** Pass, 902 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta saturation; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta saturation to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets stronger colour in its band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta saturation works: stronger colour in its band, 0.14 at the low end to 0.99 at the high end
- **Timings:** render default 180 ms; render low 139 ms; render mid 141 ms; render high 145 ms
- **Measured:** measure low 0.136; measure mid 0.926; measure high 0.994; rmse low vs source 7.30; rmse high vs source 4.76; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.20
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-047_low_mid_high.png

#### DEV-048: Colour > Magenta luminance

- **Status:** Pass, 898 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Magenta luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta luminance works: brighter in its colour band, 60.57 at the low end to 148.30 at the high end
- **Timings:** render default 199 ms; render low 137 ms; render mid 131 ms; render high 147 ms
- **Measured:** measure low 60.57; measure mid 121; measure high 148; rmse low vs source 4.94; rmse high vs source 5.84; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.41
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-048_low_mid_high.png

#### DEV-049: Colour > Shadows hue

- **Status:** Pass, 985 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Shadows hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Shadows saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows saturation 60 so the slider has something to work on 3. Set Shadows hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows hue changed the chart (change 9.44)
- **Timings:** render default 195 ms; render low 139 ms; render mid 133 ms; render high 152 ms
- **Measured:** measure low 4.47; measure mid 8.22; measure high 9.44; rmse low vs source 4.47; rmse high vs source 9.44; mean luma source 124; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.087; ramp step source 1.25; ramp step mid 1.18; gpu vs reference psnr db 96.35
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-049_low_mid_high.png

#### DEV-050: Colour > Shadows saturation

- **Status:** Pass, 928 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Shadows saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Shadows hue 220
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220 so the slider has something to work on 3. Set Shadows saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Shadows saturation changed the chart (change 10.36)
- **Timings:** render default 182 ms; render low 117 ms; render mid 145 ms; render high 131 ms
- **Measured:** measure low 0; measure mid 4.66; measure high 10.36; rmse low vs source 0; rmse high vs source 10.36; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.26; gpu vs reference psnr db 95.56
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-050_low_mid_high.png

#### DEV-051: Colour > Shadows luminance

- **Status:** Pass, 940 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Shadows luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Shadows luminance works: brighter in its tones, 18.98 at the low end to 50.25 at the high end
- **Timings:** render default 230 ms; render low 130 ms; render mid 146 ms; render high 125 ms
- **Measured:** measure low 18.98; measure mid 41.88; measure high 50.25; rmse low vs source 8.90; rmse high vs source 9.59; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.042; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.001; gpu vs reference psnr db 94.89
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-051_low_mid_high.png

#### DEV-052: Colour > Midtones hue

- **Status:** Pass, 948 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Midtones hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Midtones saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones saturation 60 so the slider has something to work on 3. Set Midtones hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones hue changed the chart (change 17.03)
- **Timings:** render default 223 ms; render low 142 ms; render mid 130 ms; render high 130 ms
- **Measured:** measure low 9.10; measure mid 14.57; measure high 17.03; rmse low vs source 9.10; rmse high vs source 17.03; mean luma source 124; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.42; ramp step mid 1.27; gpu vs reference psnr db 93.80
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-052_low_mid_high.png

#### DEV-053: Colour > Midtones saturation

- **Status:** Pass, 921 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Midtones saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Midtones hue 40
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones hue 40 so the slider has something to work on 3. Set Midtones saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midtones saturation changed the chart (change 21.45)
- **Timings:** render default 195 ms; render low 122 ms; render mid 143 ms; render high 139 ms
- **Measured:** measure low 0; measure mid 7.96; measure high 21.45; rmse low vs source 0; rmse high vs source 21.45; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.36; gpu vs reference psnr db 93.80
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-053_low_mid_high.png

#### DEV-054: Colour > Midtones luminance

- **Status:** Pass, 957 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Midtones luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Midtones luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Midtones luminance works: brighter in its tones, 100.59 at the low end to 151.59 at the high end
- **Timings:** render default 179 ms; render low 127 ms; render mid 184 ms; render high 142 ms
- **Measured:** measure low 101; measure mid 139; measure high 152; rmse low vs source 16.65; rmse high vs source 17.09; mean luma source 125; mean luma mid 130; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.59; skin hue drift mid deg 0.005; gpu vs reference psnr db 93.80
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-054_low_mid_high.png

#### DEV-055: Colour > Highlights hue

- **Status:** Pass, 947 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Highlights hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Highlights saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights saturation 60 so the slider has something to work on 3. Set Highlights hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights hue changed the chart (change 13.77)
- **Timings:** render default 192 ms; render low 138 ms; render mid 138 ms; render high 154 ms
- **Measured:** measure low 5.92; measure mid 11.82; measure high 13.77; rmse low vs source 5.92; rmse high vs source 13.77; mean luma source 124; mean luma mid 125; clip high mid pct 4.78; clip low mid pct 0.095; ramp step source 1.29; ramp step mid 1.38; gpu vs reference psnr db 94.31
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-055_low_mid_high.png

#### DEV-056: Colour > Highlights saturation

- **Status:** Pass, 884 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Highlights saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Highlights hue 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights hue 50 so the slider has something to work on 3. Set Highlights saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights saturation changed the chart (change 15.15)
- **Timings:** render default 170 ms; render low 126 ms; render mid 136 ms; render high 144 ms
- **Measured:** measure low 0; measure mid 6.76; measure high 15.15; rmse low vs source 0; rmse high vs source 15.15; mean luma source 125; mean luma mid 125; clip high mid pct 4.92; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.23; gpu vs reference psnr db 95.56
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-056_low_mid_high.png

#### DEV-057: Colour > Highlights luminance

- **Status:** Pass, 897 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Highlights luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Highlights luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its tones; no banding, clipping or skin shift at half strength
- **Actual:** Highlights luminance works: brighter in its tones, 205.90 at the low end to 228.63 at the high end
- **Timings:** render default 180 ms; render low 140 ms; render mid 131 ms; render high 129 ms
- **Measured:** measure low 206; measure mid 223; measure high 229; rmse low vs source 7.32; rmse high vs source 7.89; mean luma source 125; mean luma mid 127; clip high mid pct 0.080; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.55; skin hue drift mid deg 0.003; gpu vs reference psnr db 93.34
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-057_low_mid_high.png

#### DEV-058: Colour > Global hue

- **Status:** Pass, 973 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Global hue; range 0 to 359°; default 0; values tried 60, 150, 240; also set Global saturation 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global saturation 60 so the slider has something to work on 3. Set Global hue to 60, then 150, then 240° 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Global hue changed the chart (change 25.54)
- **Timings:** render default 215 ms; render low 138 ms; render mid 142 ms; render high 132 ms
- **Measured:** measure low 12.60; measure mid 21.95; measure high 25.54; rmse low vs source 12.60; rmse high vs source 25.54; mean luma source 123; mean luma mid 125; clip high mid pct 4.78; clip low mid pct 0.087; ramp step source 1.34; ramp step mid 1.24; gpu vs reference psnr db 91.88
- **Remark:** Tried at 60, 150 and 240
- **Pictures:** images/DEV-058_low_mid_high.png

#### DEV-059: Colour > Global saturation

- **Status:** Pass, 945 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Global saturation; range 0 to 100; default 0; values tried 0, 50, 100; also set Global hue 30
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global hue 30 so the slider has something to work on 3. Set Global saturation to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Global saturation changed the chart (change 28.27)
- **Timings:** render default 190 ms; render low 121 ms; render mid 137 ms; render high 158 ms
- **Measured:** measure low 0; measure mid 11.52; measure high 28.27; rmse low vs source 0; rmse high vs source 28.27; mean luma source 125; mean luma mid 123; clip high mid pct 4.94; clip low mid pct 0.107; ramp step source 1.00; ramp step mid 1.27; gpu vs reference psnr db 91.03
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-059_low_mid_high.png

#### DEV-060: Colour > Global luminance

- **Status:** Pass, 880 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Global luminance; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Global luminance to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter overall; no banding, clipping or skin shift at half strength
- **Actual:** Global luminance works: brighter overall, 104.74 at the low end to 145.46 at the high end
- **Timings:** render default 181 ms; render low 132 ms; render mid 131 ms; render high 122 ms
- **Measured:** measure low 105; measure mid 135; measure high 145; rmse low vs source 21.70; rmse high vs source 22.64; mean luma source 125; mean luma mid 135; clip high mid pct 0.080; clip low mid pct 0.042; ramp step source 1.00; ramp step mid 1.41; skin hue drift mid deg 0.072; gpu vs reference psnr db 91.88
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-060_low_mid_high.png

#### DEV-061: Colour > Blending

- **Status:** Pass, 984 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Blending; range 0 to 100; default 50; values tried 0, 75, 100; also set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50 so the slider has something to work on 3. Set Blending to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Blending changed the chart (change 1.59)
- **Timings:** render default 242 ms; render low 141 ms; render mid 135 ms; render high 143 ms
- **Measured:** measure low 1.59; measure mid 0.780; measure high 1.28; rmse low vs source 1.59; rmse high vs source 1.28; mean luma source 124; mean luma mid 125; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.31; ramp step mid 1.23; gpu vs reference psnr db 94.31
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-061_low_mid_high.png

#### DEV-062: Colour > Balance

- **Status:** Pass, 992 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Colour; slider Balance; range -100 to 100; default 0; values tried -100, 50, 100; also set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Shadows hue 220, Shadows saturation 50, Highlights hue 40, Highlights saturation 50 so the slider has something to work on 3. Set Balance to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Balance changed the chart (change 6.12)
- **Timings:** render default 213 ms; render low 150 ms; render mid 138 ms; render high 146 ms
- **Measured:** measure low 6.12; measure mid 2.47; measure high 5.02; rmse low vs source 6.12; rmse high vs source 5.02; mean luma source 124; mean luma mid 124; clip high mid pct 4.93; clip low mid pct 0.095; ramp step source 1.31; ramp step mid 1.23; gpu vs reference psnr db 93.80
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-062_low_mid_high.png

#### DEV-063: Colour > Black & white

- **Status:** Pass, 831 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Black & white; range 0 to 1; default 0; values tried 0, 0.5, 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white to 0, then 0.5, then 1 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets colour goes away (black and white); no banding, clipping or skin shift at half strength
- **Actual:** Black & white works: colour goes away (black and white), -0.18 at the low end to -0.00 at the high end
- **Timings:** render default 180 ms; render low 129 ms; render mid 139 ms; render high 126 ms
- **Measured:** measure low -0.183; measure mid 0; measure high 0; rmse low vs source 0; rmse high vs source 31.29; mean luma source 125; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99
- **Remark:** Tried at 0, 0.50 and 1
- **Pictures:** images/DEV-063_low_mid_high.png

#### DEV-064: Colour > Red

- **Status:** Pass, 891 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Red; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Red to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Red works: brighter in its colour band, 77.20 at the low end to 167.00 at the high end
- **Timings:** render default 184 ms; render low 139 ms; render mid 154 ms; render high 147 ms
- **Measured:** measure low 77.20; measure mid 139; measure high 167; rmse low vs source 4.73; rmse high vs source 6.61; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 47.29
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-064_low_mid_high.png

#### DEV-065: Colour > Orange

- **Status:** Pass, 881 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Orange; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Orange to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Orange works: brighter in its colour band, 108.77 at the low end to 207.79 at the high end
- **Timings:** render default 205 ms; render low 132 ms; render mid 148 ms; render high 128 ms
- **Measured:** measure low 109; measure mid 177; measure high 208; rmse low vs source 6.34; rmse high vs source 8.09; mean luma source 127; mean luma mid 128; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 46.68
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-065_low_mid_high.png

#### DEV-066: Colour > Yellow

- **Status:** Pass, 858 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Yellow; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Yellow to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Yellow works: brighter in its colour band, 136.89 at the low end to 255.00 at the high end
- **Timings:** render default 196 ms; render low 133 ms; render mid 135 ms; render high 137 ms
- **Measured:** measure low 137; measure mid 239; measure high 255; rmse low vs source 8.90; rmse high vs source 8.44; mean luma source 127; mean luma mid 128; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 45.86
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-066_low_mid_high.png

#### DEV-067: Colour > Green

- **Status:** Pass, 836 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Green; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Green to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Green works: brighter in its colour band, 124.74 at the low end to 255.00 at the high end
- **Timings:** render default 184 ms; render low 132 ms; render mid 130 ms; render high 119 ms
- **Measured:** measure low 125; measure mid 219; measure high 255; rmse low vs source 11.84; rmse high vs source 14.53; mean luma source 127; mean luma mid 129; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 42.00
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-067_low_mid_high.png

#### DEV-068: Colour > Aqua

- **Status:** Pass, 877 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Aqua; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Aqua to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Aqua works: brighter in its colour band, 136.16 at the low end to 255.00 at the high end
- **Timings:** render default 205 ms; render low 130 ms; render mid 145 ms; render high 126 ms
- **Measured:** measure low 136; measure mid 223; measure high 255; rmse low vs source 6.66; rmse high vs source 8.20; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 45.42
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-068_low_mid_high.png

#### DEV-069: Colour > Blue

- **Status:** Pass, 889 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Blue; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Blue to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Blue works: brighter in its colour band, 70.01 at the low end to 152.00 at the high end
- **Timings:** render default 187 ms; render low 129 ms; render mid 149 ms; render high 133 ms
- **Measured:** measure low 70.01; measure mid 126; measure high 152; rmse low vs source 4.26; rmse high vs source 5.99; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.16
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-069_low_mid_high.png

#### DEV-070: Colour > Purple

- **Status:** Pass, 870 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Purple; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Purple to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Purple works: brighter in its colour band, 74.17 at the low end to 137.96 at the high end
- **Timings:** render default 193 ms; render low 131 ms; render mid 136 ms; render high 139 ms
- **Measured:** measure low 74.17; measure mid 119; measure high 138; rmse low vs source 3.46; rmse high vs source 4.52; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 50.62
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-070_low_mid_high.png

#### DEV-071: Colour > Magenta

- **Status:** Pass, 858 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Colour; slider Magenta; range -100 to 100; default 0; values tried -100, 50, 100; also set Black & white 1
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Black & white 1 so the slider has something to work on 3. Set Magenta to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets brighter in its colour band; no banding, clipping or skin shift at half strength
- **Actual:** Magenta works: brighter in its colour band, 86.64 at the low end to 169.00 at the high end
- **Timings:** render default 191 ms; render low 133 ms; render mid 142 ms; render high 138 ms
- **Measured:** measure low 86.64; measure mid 144; measure high 169; rmse low vs source 4.52; rmse high vs source 6.01; mean luma source 127; mean luma mid 127; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 48.13
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-071_low_mid_high.png

#### DEV-072: Effects > Texture

- **Status:** Pass, 890 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Texture; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Texture to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Texture works: more fine detail, 82.95 at the low end to 148.73 at the high end
- **Timings:** render default 199 ms; render low 126 ms; render mid 125 ms; render high 171 ms
- **Measured:** measure low 82.95; measure mid 139; measure high 149; rmse low vs source 3.64; rmse high vs source 17.47; mean luma source 125; mean luma mid 124; clip high mid pct 4.82; clip low mid pct 2.69; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.075; gpu vs reference psnr db 98.57
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-072_low_mid_high.png

#### DEV-073: Effects > Clarity

- **Status:** Pass, 851 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Clarity; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Clarity to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Clarity works: more fine detail, 87.36 at the low end to 90.39 at the high end
- **Timings:** render default 165 ms; render low 115 ms; render mid 132 ms; render high 115 ms
- **Measured:** measure low 87.36; measure mid 89.28; measure high 90.39; rmse low vs source 1.91; rmse high vs source 3.91; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.48; skin hue drift mid deg 0.007; gpu vs reference psnr db 97.32
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-073_low_mid_high.png

#### DEV-074: Effects > Dehaze

- **Status:** Pass, 939 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Dehaze; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Dehaze to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more contrast; no banding, clipping or skin shift at half strength
- **Actual:** Dehaze works: more contrast, 40.09 at the low end to 70.68 at the high end
- **Timings:** render default 194 ms; render low 122 ms; render mid 127 ms; render high 133 ms
- **Measured:** measure low 40.09; measure mid 73.11; measure high 70.68; rmse low vs source 65.54; rmse high vs source 23.04; mean luma source 125; mean luma mid 114; clip high mid pct 0; clip low mid pct 0.118; ramp step source 1.00; ramp step mid 5.66; skin hue drift mid deg 1.22; gpu vs reference psnr db 97.32
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-074_low_mid_high.png

#### DEV-075: Effects > Vignette

- **Status:** Pass, 930 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Vignette; range -100 to 100; default 0; values tried -100, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette to -100, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets lighter corners; no banding, clipping or skin shift at half strength
- **Actual:** Vignette works: lighter corners, 42.32 at the low end to 115.23 at the high end
- **Timings:** render default 202 ms; render low 129 ms; render mid 124 ms; render high 130 ms
- **Measured:** measure low 42.32; measure mid 107; measure high 115; rmse low vs source 45.33; rmse high vs source 18.26; mean luma source 125; mean luma mid 131; clip high mid pct 0.881; clip low mid pct 0.064; ramp step source 1.00; ramp step mid 1.52; skin hue drift mid deg 0.054; gpu vs reference psnr db 99
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-075_low_mid_high.png

#### DEV-076: Effects > Midpoint

- **Status:** Pass, 898 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Midpoint; range 0 to 100; default 50; values tried 0, 75, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Midpoint to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Midpoint changed the chart (change 28.83)
- **Timings:** render default 212 ms; render low 126 ms; render mid 128 ms; render high 129 ms
- **Measured:** measure low 28.83; measure mid 17.33; measure high 27.33; rmse low vs source 28.83; rmse high vs source 27.33; mean luma source 104; mean luma mid 117; clip high mid pct 0; clip low mid pct 0.251; ramp step source 1.03; ramp step mid 1.17; gpu vs reference psnr db 97.32
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-076_low_mid_high.png

#### DEV-077: Effects > Feather

- **Status:** Pass, 868 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Feather; range 0 to 100; default 50; values tried 0, 75, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Feather to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Feather changed the chart (change 9.98)
- **Timings:** render default 167 ms; render low 121 ms; render mid 135 ms; render high 124 ms
- **Measured:** measure low 9.98; measure mid 3.25; measure high 5.57; rmse low vs source 9.98; rmse high vs source 5.57; mean luma source 104; mean luma mid 103; clip high mid pct 0; clip low mid pct 0.770; ramp step source 1.03; ramp step mid 1.07; gpu vs reference psnr db 94.89
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-077_low_mid_high.png

#### DEV-078: Effects > Roundness

- **Status:** Pass, 897 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Roundness; range -100 to 100; default 0; values tried -100, 50, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Roundness to -100, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Roundness changed the chart (change 10.84)
- **Timings:** render default 195 ms; render low 117 ms; render mid 142 ms; render high 120 ms
- **Measured:** measure low 10.84; measure mid 2.89; measure high 6.11; rmse low vs source 10.84; rmse high vs source 6.11; mean luma source 104; mean luma mid 104; clip high mid pct 0; clip low mid pct 1.16; ramp step source 1.03; ramp step mid 1.03; gpu vs reference psnr db 98.57
- **Remark:** Tried at -100, 50 and 100
- **Pictures:** images/DEV-078_low_mid_high.png

#### DEV-079: Effects > Highlights

- **Status:** Pass, 909 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Highlights; range 0 to 100; default 0; values tried 0, 50, 100; also set Vignette -60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Vignette -60 so the slider has something to work on 3. Set Highlights to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Highlights changed the chart (change 18.76)
- **Timings:** render default 186 ms; render low 128 ms; render mid 129 ms; render high 129 ms
- **Measured:** measure low 0; measure mid 8.74; measure high 18.76; rmse low vs source 0; rmse high vs source 18.76; mean luma source 104; mean luma mid 107; clip high mid pct 0; clip low mid pct 1.17; ramp step source 1.03; ramp step mid 1.21; gpu vs reference psnr db 97.32
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-079_low_mid_high.png

#### DEV-080: Effects > Grain

- **Status:** Pass, 878 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Effects; slider Grain; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more grain on the flat grey patch; no banding, clipping or skin shift at half strength
- **Actual:** Grain works: more grain on the flat grey patch, 0.00 at the low end to 8.02 at the high end
- **Timings:** render default 191 ms; render low 139 ms; render mid 125 ms; render high 144 ms
- **Measured:** measure low 0; measure mid 4.03; measure high 8.02; rmse low vs source 0; rmse high vs source 6.55; mean luma source 125; mean luma mid 125; clip high mid pct 0.806; clip low mid pct 0.278; ramp step source 1.00; ramp step mid 3.62; skin hue drift mid deg 0; gpu vs reference psnr db 103
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-080_low_mid_high.png

#### DEV-081: Effects > Size

- **Status:** Pass, 858 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Size; range 0 to 100; default 25; values tried 0, 62.5, 100; also set Grain 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain 60 so the slider has something to work on 3. Set Size to 0, then 62.5, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Size changed the chart (change 5.54)
- **Timings:** render default 202 ms; render low 122 ms; render mid 118 ms; render high 127 ms
- **Measured:** measure low 4.81; measure mid 5.55; measure high 5.54; rmse low vs source 4.81; rmse high vs source 5.54; mean luma source 125; mean luma mid 125; clip high mid pct 1.01; clip low mid pct 0.433; ramp step source 4.14; ramp step mid 4.14; gpu vs reference psnr db 94.89
- **Remark:** Tried at 0, 62.50 and 100
- **Pictures:** images/DEV-081_low_mid_high.png

#### DEV-082: Effects > Roughness

- **Status:** Pass, 886 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Effects; slider Roughness; range 0 to 100; default 50; values tried 0, 75, 100; also set Grain 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Grain 60 so the slider has something to work on 3. Set Roughness to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Roughness changed the chart (change 1.56)
- **Timings:** render default 198 ms; render low 135 ms; render mid 125 ms; render high 124 ms
- **Measured:** measure low 1.56; measure mid 0.856; measure high 1.56; rmse low vs source 1.56; rmse high vs source 1.56; mean luma source 125; mean luma mid 125; clip high mid pct 0.911; clip low mid pct 0.411; ramp step source 4.14; ramp step mid 3.97; gpu vs reference psnr db 99
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-082_low_mid_high.png

#### DEV-083: Detail > Sharpening

- **Status:** Pass, 885 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Sharpening; range 0 to 150; default 0; values tried 0, 75, 150
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening to 0, then 75, then 150 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets more fine detail; no banding, clipping or skin shift at half strength
- **Actual:** Sharpening works: more fine detail, 88.10 at the low end to 148.75 at the high end
- **Timings:** render default 193 ms; render low 135 ms; render mid 131 ms; render high 131 ms
- **Measured:** measure low 88.10; measure mid 145; measure high 149; rmse low vs source 0; rmse high vs source 16.08; mean luma source 125; mean luma mid 124; clip high mid pct 3.06; clip low mid pct 5.30; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.118; gpu vs reference psnr db 95.56
- **Remark:** Tried at 0, 75 and 150
- **Pictures:** images/DEV-083_low_mid_high.png

#### DEV-084: Detail > Radius

- **Status:** Pass, 912 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Radius; range 0.5 to 3; default 1; values tried 0.5, 2, 3; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Radius to 0.5, then 2, then 3 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Radius changed the chart (change 4.31)
- **Timings:** render default 197 ms; render low 141 ms; render mid 141 ms; render high 144 ms
- **Measured:** measure low 4.31; measure mid 2.21; measure high 3.12; rmse low vs source 4.31; rmse high vs source 3.12; mean luma source 124; mean luma mid 124; clip high mid pct 5.13; clip low mid pct 8.89; ramp step source 1.00; ramp step mid 1.07; gpu vs reference psnr db 100
- **Remark:** Tried at 0.50, 2 and 3
- **Pictures:** images/DEV-084_low_mid_high.png

#### DEV-085: Detail > Detail

- **Status:** Pass, 886 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 25; values tried 0, 62.5, 100; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Detail to 0, then 62.5, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 0.60)
- **Timings:** render default 203 ms; render low 136 ms; render mid 149 ms; render high 124 ms
- **Measured:** measure low 0.386; measure mid 0.452; measure high 0.604; rmse low vs source 0.386; rmse high vs source 0.604; mean luma source 124; mean luma mid 124; clip high mid pct 3.09; clip low mid pct 8.23; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99
- **Remark:** Tried at 0, 62.50 and 100
- **Pictures:** images/DEV-085_low_mid_high.png

#### DEV-086: Detail > Masking

- **Status:** Pass, 965 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Masking; range 0 to 100; default 0; values tried 0, 50, 100; also set Sharpening 90
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Sharpening 90 so the slider has something to work on 3. Set Masking to 0, then 50, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Masking changed the chart (change 8.40)
- **Timings:** render default 197 ms; render low 132 ms; render mid 165 ms; render high 188 ms
- **Measured:** measure low 0; measure mid 8.06; measure high 8.40; rmse low vs source 0; rmse high vs source 8.40; mean luma source 124; mean luma mid 124; clip high mid pct 0.786; clip low mid pct 4.61; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 99
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-086_low_mid_high.png

#### DEV-087: Detail > Noise reduction

- **Status:** Pass, 933 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Noise reduction; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Noise reduction to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets less noise in the noisy patch; no banding, clipping or skin shift at half strength
- **Actual:** Noise reduction works: less noise in the noisy patch, -8.15 at the low end to -4.25 at the high end
- **Timings:** render default 187 ms; render low 134 ms; render mid 134 ms; render high 131 ms
- **Measured:** measure low -8.15; measure mid -6.61; measure high -4.25; rmse low vs source 0; rmse high vs source 1.95; mean luma source 125; mean luma mid 125; clip high mid pct 0.061; clip low mid pct 0.093; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0; gpu vs reference psnr db 103
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-087_low_mid_high.png

#### DEV-088: Detail > Detail

- **Status:** Pass, 913 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 50; values tried 0, 75, 100; also set Noise reduction 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Noise reduction 60 so the slider has something to work on 3. Set Detail to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a visible change; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 0.80)
- **Timings:** render default 193 ms; render low 132 ms; render mid 134 ms; render high 135 ms
- **Measured:** measure low 0.550; measure mid 0.444; measure high 0.804; rmse low vs source 0.550; rmse high vs source 0.804; mean luma source 125; mean luma mid 125; clip high mid pct 0.058; clip low mid pct 0.089; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-088_low_mid_high.png

#### DEV-089: Detail > Colour noise

- **Status:** Pass, 902 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** group Detail; slider Colour noise; range 0 to 100; default 0; values tried 0, 50, 100
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Colour noise to 0, then 50, then 100 3. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets less colour noise in the noisy patch; no banding, clipping or skin shift at half strength
- **Actual:** Colour noise works: less colour noise in the noisy patch, -5.22 at the low end to -1.29 at the high end
- **Timings:** render default 182 ms; render low 122 ms; render mid 129 ms; render high 138 ms
- **Measured:** measure low -5.22; measure mid -2.36; measure high -1.29; rmse low vs source 0; rmse high vs source 1.93; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.056; gpu vs reference psnr db 99
- **Remark:** Tried at 0, 50 and 100
- **Pictures:** images/DEV-089_low_mid_high.png

#### DEV-090: Detail > Detail

- **Status:** Pass, 913 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** group Detail; slider Detail; range 0 to 100; default 50; values tried 0, 75, 100; also set Colour noise 60
- **Steps:** 1. Open the test chart in the editor's develop engine 2. Set Colour noise 60 so the slider has something to work on 3. Set Detail to 0, then 75, then 100 4. Measure each result against the chart and time each render
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on; no banding, clipping or skin shift at half strength
- **Actual:** Detail changed the chart (change 1.07)
- **Timings:** render default 205 ms; render low 126 ms; render mid 130 ms; render high 133 ms
- **Measured:** measure low 0.851; measure mid 0.576; measure high 1.07; rmse low vs source 0.851; rmse high vs source 1.07; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; gpu vs reference psnr db 100
- **Remark:** Tried at 0, 75 and 100
- **Pictures:** images/DEV-090_low_mid_high.png

#### DEV-MIX-01: Combined edit: Bright and airy

- **Status:** Pass, 1981 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure 0.6; Highlights -40; Shadows 40; Vibrance 20
- **Steps:** 1. Set Exposure 0.6, Highlights -40, Shadows 40, Vibrance 20 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Bright and airy: 5 of 5 pictures fine (chart: change 20.0, brightness 125 to 143, contrast 74 to 71, saturation 0.18 to 0.19)
- **Timings:** render chart 215 ms; render astronaut 400 ms; render coffee 266 ms; render chelsea 218 ms; render rocket 261 ms
- **Measured:** chart change rmse 20.03; chart mean luma before 125; chart mean luma after 143; chart contrast before 73.52; chart contrast after 70.52; chart saturation before 0.183; chart saturation after 0.189; chart warmth shift 2.50; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0.032; chart highlight detail kept pct 34.30; chart shadow detail kept pct 164; chart ramp step before 1.00; chart ramp step after 1.93; chart skin hue drift deg 0.067; astronaut change rmse 19.35; astronaut mean luma before 113; astronaut mean luma after 128; astronaut contrast before 75.37; astronaut contrast after 76.90; astronaut saturation before 0.357; astronaut saturation after 0.354; astronaut warmth shift 7.67; astronaut clip high before pct 0.861; astronaut clip high after pct 0.014; astronaut clip low before pct 12.36; astronaut clip low after pct 11.11; astronaut skin hue drift deg 0.223; coffee change rmse 23.19; coffee mean luma before 98.31; coffee mean luma after 117; coffee contrast before 58.28; coffee contrast after 57.17; coffee saturation before 0.727; coffee saturation after 0.722; coffee warmth shift 24.83; coffee clip high before pct 0.270; coffee clip high after pct 0.023; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.054; chelsea change rmse 19.57; chelsea mean luma before 117; chelsea mean luma after 136; chelsea contrast before 32.14; chelsea contrast after 28.96; chelsea saturation before 0.432; chelsea saturation after 0.445; chelsea warmth shift 14.10; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.052; rocket change rmse 28.59; rocket mean luma before 56.39; rocket mean luma after 79.20; rocket contrast before 32.30; rocket contrast after 33.52; rocket saturation before 0.623; rocket saturation after 0.645; rocket warmth shift -25.01; rocket clip high before pct 0.298; rocket clip high after pct 0.054; rocket clip low before pct 0.090; rocket clip low after pct 0.034; rocket skin hue drift deg 0.023; gpu vs reference psnr db 94.89
- **Remark:** Highlights are compressed (34% of their detail kept)
- **Remark:** Settings: Exposure 0.60, Highlights -40, Shadows 40, Vibrance 20
- **Pictures:** images/DEV-MIX-01_results.png

#### DEV-MIX-02: Combined edit: Moody contrast

- **Status:** Pass, 1799 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure -0.3; Contrast 40; Clarity 25; Vignette -30
- **Steps:** 1. Set Exposure -0.3, Contrast 40, Clarity 25, Vignette -30 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Moody contrast: 5 of 5 pictures fine (chart: change 24.0, brightness 125 to 104, contrast 74 to 69, saturation 0.18 to 0.19)
- **Timings:** render chart 211 ms; render astronaut 358 ms; render coffee 230 ms; render chelsea 175 ms; render rocket 233 ms
- **Measured:** chart change rmse 24.01; chart mean luma before 125; chart mean luma after 104; chart contrast before 73.52; chart contrast after 69.31; chart saturation before 0.183; chart saturation after 0.186; chart warmth shift -1.44; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 4.45; chart highlight detail kept pct 147; chart shadow detail kept pct 38.83; chart ramp step before 1.00; chart ramp step after 1.34; chart skin hue drift deg 0.008; astronaut change rmse 21.78; astronaut mean luma before 113; astronaut mean luma after 95.82; astronaut contrast before 75.37; astronaut contrast after 69.84; astronaut saturation before 0.357; astronaut saturation after 0.364; astronaut warmth shift -7.67; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 14.02; astronaut skin hue drift deg 0.004; coffee change rmse 23.48; coffee mean luma before 98.31; coffee mean luma after 79.25; coffee contrast before 58.28; coffee contrast after 54.75; coffee saturation before 0.727; coffee saturation after 0.745; coffee warmth shift -21.38; coffee clip high before pct 0.270; coffee clip high after pct 0.001; coffee clip low before pct 0; coffee clip low after pct 0.105; coffee skin hue drift deg 0.001; chelsea change rmse 24.00; chelsea mean luma before 117; chelsea mean luma after 95.08; chelsea contrast before 32.14; chelsea contrast after 32.39; chelsea saturation before 0.432; chelsea saturation after 0.444; chelsea warmth shift -10.45; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0.001; chelsea skin hue drift deg 0.002; rocket change rmse 20.76; rocket mean luma before 56.39; rocket mean luma after 38.52; rocket contrast before 32.30; rocket contrast after 29.82; rocket saturation before 0.623; rocket saturation after 0.658; rocket warmth shift 12.45; rocket clip high before pct 0.298; rocket clip high after pct 0; rocket clip low before pct 0.090; rocket clip low after pct 0.432; rocket skin hue drift deg 0.007; gpu vs reference psnr db 93.80
- **Remark:** Shadows are compressed (39% of their detail kept)
- **Remark:** Settings: Exposure -0.30, Contrast 40, Clarity 25, Vignette -30
- **Pictures:** images/DEV-MIX-02_results.png

#### DEV-MIX-03: Combined edit: Warm sunset

- **Status:** Pass, 1910 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Temp 35; Tint 8; Saturation 15; Dehaze 15
- **Steps:** 1. Set Temp 35, Tint 8, Saturation 15, Dehaze 15 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Warm sunset: 5 of 5 pictures fine (chart: change 7.7, brightness 125 to 122, contrast 74 to 74, saturation 0.18 to 0.28)
- **Timings:** render chart 203 ms; render astronaut 405 ms; render coffee 248 ms; render chelsea 197 ms; render rocket 260 ms
- **Measured:** chart change rmse 7.67; chart mean luma before 125; chart mean luma after 122; chart contrast before 73.52; chart contrast after 74.12; chart saturation before 0.183; chart saturation after 0.282; chart warmth shift 11.23; chart clip high before pct 0.063; chart clip high after pct 4.97; chart clip low before pct 0.095; chart clip low after pct 0.111; chart highlight detail kept pct 95.10; chart shadow detail kept pct 101; chart ramp step before 1.00; chart ramp step after 2.77; chart skin hue drift deg 1.11; astronaut change rmse 5.67; astronaut mean luma before 113; astronaut mean luma after 111; astronaut contrast before 75.37; astronaut contrast after 74.84; astronaut saturation before 0.357; astronaut saturation after 0.406; astronaut warmth shift 9.63; astronaut clip high before pct 0.861; astronaut clip high after pct 1.50; astronaut clip low before pct 12.36; astronaut clip low after pct 12.40; astronaut skin hue drift deg 1.34; coffee change rmse 5.16; coffee mean luma before 98.31; coffee mean luma after 96.44; coffee contrast before 58.28; coffee contrast after 57.95; coffee saturation before 0.727; coffee saturation after 0.775; coffee warmth shift 8.51; coffee clip high before pct 0.270; coffee clip high after pct 2.07; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.523; chelsea change rmse 5.28; chelsea mean luma before 117; chelsea mean luma after 115; chelsea contrast before 32.14; chelsea contrast after 32.25; chelsea saturation before 0.432; chelsea saturation after 0.497; chelsea warmth shift 10.40; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 1.61; rocket change rmse 4.26; rocket mean luma before 56.39; rocket mean luma after 54.71; rocket contrast before 32.30; rocket contrast after 32.28; rocket saturation before 0.623; rocket saturation after 0.667; rocket warmth shift -2.12; rocket clip high before pct 0.298; rocket clip high after pct 0.375; rocket clip low before pct 0.090; rocket clip low after pct 0.101; rocket skin hue drift deg 0.855; gpu vs reference psnr db 92.20
- **Remark:** Settings: Temp 35, Tint 8, Saturation 15, Dehaze 15
- **Pictures:** images/DEV-MIX-03_results.png

#### DEV-MIX-04: Combined edit: Film

- **Status:** Pass, 1910 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Contrast -15; Blacks 25; Grain 35; Shadows saturation 30; Shadows hue 200
- **Steps:** 1. Set Contrast -15, Blacks 25, Grain 35, Shadows saturation 30, Shadows hue 200 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Film: 5 of 5 pictures fine (chart: change 7.2, brightness 125 to 125, contrast 74 to 67, saturation 0.18 to 0.25)
- **Timings:** render chart 204 ms; render astronaut 396 ms; render coffee 252 ms; render chelsea 204 ms; render rocket 259 ms
- **Measured:** chart change rmse 7.19; chart mean luma before 125; chart mean luma after 125; chart contrast before 73.52; chart contrast after 67.03; chart saturation before 0.183; chart saturation after 0.253; chart warmth shift -3.05; chart clip high before pct 0.063; chart clip high after pct 0; chart clip low before pct 0.095; chart clip low after pct 0; chart highlight detail kept pct 95.73; chart shadow detail kept pct 94.20; chart ramp step before 1.00; chart ramp step after 2.69; chart skin hue drift deg 0.255; astronaut change rmse 6.92; astronaut mean luma before 113; astronaut mean luma after 114; astronaut contrast before 75.37; astronaut contrast after 69.57; astronaut saturation before 0.357; astronaut saturation after 0.375; astronaut warmth shift -1.72; astronaut clip high before pct 0.861; astronaut clip high after pct 0; astronaut clip low before pct 12.36; astronaut clip low after pct 0; astronaut skin hue drift deg 0.693; coffee change rmse 6.99; coffee mean luma before 98.31; coffee mean luma after 101; coffee contrast before 58.28; coffee contrast after 52.51; coffee saturation before 0.727; coffee saturation after 0.693; coffee warmth shift -0.996; coffee clip high before pct 0.270; coffee clip high after pct 0; coffee clip low before pct 0; coffee clip low after pct 0; coffee skin hue drift deg 0.035; chelsea change rmse 4.05; chelsea mean luma before 117; chelsea mean luma after 118; chelsea contrast before 32.14; chelsea contrast after 29.28; chelsea saturation before 0.432; chelsea saturation after 0.421; chelsea warmth shift -0.996; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.301; rocket change rmse 9.53; rocket mean luma before 56.39; rocket mean luma after 62.08; rocket contrast before 32.30; rocket contrast after 29.14; rocket saturation before 0.623; rocket saturation after 0.691; rocket warmth shift -14.46; rocket clip high before pct 0.298; rocket clip high after pct 0.001; rocket clip low before pct 0.090; rocket clip low after pct 0; rocket skin hue drift deg 2.12; gpu vs reference psnr db 91.88
- **Remark:** Settings: Contrast -15, Blacks 25, Grain 35, Shadows saturation 30, Shadows hue 200
- **Pictures:** images/DEV-MIX-04_results.png

#### DEV-MIX-05: Combined edit: Night clean-up

- **Status:** Pass, 2497 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Shadows 50; Noise reduction 60; Colour noise 60; Sharpening 40
- **Steps:** 1. Set Shadows 50, Noise reduction 60, Colour noise 60, Sharpening 40 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Night clean-up: 5 of 5 pictures fine (chart: change 10.8, brightness 125 to 130, contrast 74 to 73, saturation 0.18 to 0.18)
- **Timings:** render chart 223 ms; render astronaut 423 ms; render coffee 267 ms; render chelsea 207 ms; render rocket 283 ms
- **Measured:** chart change rmse 10.80; chart mean luma before 125; chart mean luma after 130; chart contrast before 73.52; chart contrast after 73.39; chart saturation before 0.183; chart saturation after 0.180; chart warmth shift 0.055; chart clip high before pct 0.063; chart clip high after pct 0.487; chart clip low before pct 0.095; chart clip low after pct 0.109; chart highlight detail kept pct 99.30; chart shadow detail kept pct 143; chart ramp step before 1.00; chart ramp step after 1.28; chart skin hue drift deg 0.079; astronaut change rmse 8.51; astronaut mean luma before 113; astronaut mean luma after 117; astronaut contrast before 75.37; astronaut contrast after 73.36; astronaut saturation before 0.357; astronaut saturation after 0.357; astronaut warmth shift 2.98; astronaut clip high before pct 0.861; astronaut clip high after pct 1.27; astronaut clip low before pct 12.36; astronaut clip low after pct 11.27; astronaut skin hue drift deg 0.237; coffee change rmse 10.11; coffee mean luma before 98.31; coffee mean luma after 104; coffee contrast before 58.28; coffee contrast after 54.88; coffee saturation before 0.727; coffee saturation after 0.720; coffee warmth shift 9.15; coffee clip high before pct 0.270; coffee clip high after pct 0.676; coffee clip low before pct 0; coffee clip low after pct 0.006; coffee skin hue drift deg 0.066; chelsea change rmse 3.65; chelsea mean luma before 117; chelsea mean luma after 119; chelsea contrast before 32.14; chelsea contrast after 30.11; chelsea saturation before 0.432; chelsea saturation after 0.430; chelsea warmth shift 0.963; chelsea clip high before pct 0; chelsea clip high after pct 0.001; chelsea clip low before pct 0; chelsea clip low after pct 0; chelsea skin hue drift deg 0.021; rocket change rmse 14.70; rocket mean luma before 56.39; rocket mean luma after 68.21; rocket contrast before 32.30; rocket contrast after 30.34; rocket saturation before 0.623; rocket saturation after 0.591; rocket warmth shift -10.02; rocket clip high before pct 0.298; rocket clip high after pct 0.367; rocket clip low before pct 0.090; rocket clip low after pct 0.043; rocket skin hue drift deg 2.25; gpu vs reference psnr db 93.34
- **Remark:** Settings: Shadows 50, Noise reduction 60, Colour noise 60, Sharpening 40
- **Pictures:** images/DEV-MIX-05_results.png

#### DEV-MIX-06: Combined edit: Black and white

- **Status:** Pass, 3105 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Black & white 1; Contrast 30; Red 30; Blue -30
- **Steps:** 1. Set Black & white 1, Contrast 30, Red 30, Blue -30 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Black and white: 5 of 5 pictures fine (chart: change 33.6, brightness 125 to 128, contrast 74 to 79, saturation 0.18 to 0.00)
- **Timings:** render chart 418 ms; render astronaut 681 ms; render coffee 448 ms; render chelsea 338 ms; render rocket 639 ms
- **Measured:** chart change rmse 33.58; chart mean luma before 125; chart mean luma after 128; chart contrast before 73.52; chart contrast after 78.51; chart saturation before 0.183; chart saturation after 0; chart warmth shift -10.43; chart clip high before pct 0.063; chart clip high after pct 0.086; chart clip low before pct 0.095; chart clip low after pct 0.124; chart highlight detail kept pct 79.25; chart shadow detail kept pct 75.31; chart ramp step before 1.00; chart ramp step after 1.45; astronaut change rmse 34.68; astronaut mean luma before 113; astronaut mean luma after 122; astronaut contrast before 75.37; astronaut contrast after 79.55; astronaut saturation before 0.357; astronaut saturation after 0; astronaut warmth shift -45.09; astronaut clip high before pct 0.861; astronaut clip high after pct 0.729; astronaut clip low before pct 12.36; astronaut clip low after pct 13.00; coffee change rmse 51.09; coffee mean luma before 98.31; coffee mean luma after 110; coffee contrast before 58.28; coffee contrast after 60.20; coffee saturation before 0.727; coffee saturation after 0; coffee warmth shift -107; coffee clip high before pct 0.270; coffee clip high after pct 0.049; coffee clip low before pct 0; coffee clip low after pct 0.002; chelsea change rmse 27.81; chelsea mean luma before 117; chelsea mean luma after 121; chelsea contrast before 32.14; chelsea contrast after 36.63; chelsea saturation before 0.432; chelsea saturation after 0; chelsea warmth shift -60.88; chelsea clip high before pct 0; chelsea clip high after pct 0; chelsea clip low before pct 0; chelsea clip low after pct 0; rocket change rmse 26.37; rocket mean luma before 56.39; rocket mean luma after 51.20; rocket contrast before 32.30; rocket contrast after 34.25; rocket saturation before 0.623; rocket saturation after 0; rocket warmth shift 40.03; rocket clip high before pct 0.298; rocket clip high after pct 0.015; rocket clip low before pct 0.090; rocket clip low after pct 0.148; gpu vs reference psnr db 47.34
- **Remark:** Settings: Black & white 1, Contrast 30, Red 30, Blue -30
- **Pictures:** images/DEV-MIX-06_results.png

#### DEV-MIX-07: Combined edit: Strong (stress)

- **Status:** Warning, 2018 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** Exposure 2; Contrast 100; Saturation 100; Clarity 100; Dehaze 100
- **Steps:** 1. Set Exposure 2, Contrast 100, Saturation 100, Clarity 100, Dehaze 100 2. Render the test chart and the sample photos 3. Check clipping, banding, skin tones and time
- **Expected:** A typical real edit stays natural: no banding, no hard clipping, skin stays natural
- **Actual:** Strong (stress): 0 of 5 pictures fine (chart: change 58.6, brightness 125 to 170, contrast 74 to 94, saturation 0.18 to 0.18)
- **Timings:** render chart 203 ms; render astronaut 413 ms; render coffee 270 ms; render chelsea 201 ms; render rocket 272 ms
- **Measured:** chart change rmse 58.60; chart mean luma before 125; chart mean luma after 170; chart contrast before 73.52; chart contrast after 93.94; chart saturation before 0.183; chart saturation after 0.180; chart warmth shift 7.96; chart clip high before pct 0.063; chart clip high after pct 54.66; chart clip low before pct 0.095; chart clip low after pct 5.00; chart highlight detail kept pct 0.000; chart shadow detail kept pct 73.78; chart ramp step before 1.00; chart ramp step after 10.72; chart skin hue drift deg 0.455; astronaut change rmse 58.39; astronaut mean luma before 113; astronaut mean luma after 157; astronaut contrast before 75.37; astronaut contrast after 97.02; astronaut saturation before 0.357; astronaut saturation after 0.334; astronaut warmth shift 2.99; astronaut clip high before pct 0.861; astronaut clip high after pct 63.29; astronaut clip low before pct 12.36; astronaut clip low after pct 13.81; astronaut skin hue drift deg 0.903; coffee change rmse 60.97; coffee mean luma before 98.31; coffee mean luma after 145; coffee contrast before 58.28; coffee contrast after 71.97; coffee saturation before 0.727; coffee saturation after 0.600; coffee warmth shift 6.19; coffee clip high before pct 0.270; coffee clip high after pct 76.06; coffee clip low before pct 0; coffee clip low after pct 0.066; coffee skin hue drift deg 2.14; chelsea change rmse 80.55; chelsea mean luma before 117; chelsea mean luma after 194; chelsea contrast before 32.14; chelsea contrast after 41.60; chelsea saturation before 0.432; chelsea saturation after 0.431; chelsea warmth shift 39.54; chelsea clip high before pct 0; chelsea clip high after pct 85.65; chelsea clip low before pct 0; chelsea clip low after pct 0.016; chelsea skin hue drift deg 0.208; rocket change rmse 54.93; rocket mean luma before 56.39; rocket mean luma after 82.82; rocket contrast before 32.30; rocket contrast after 59.69; rocket saturation before 0.623; rocket saturation after 0.802; rocket warmth shift -53.49; rocket clip high before pct 0.298; rocket clip high after pct 19.87; rocket clip low before pct 0.090; rocket clip low after pct 0.313; rocket skin hue drift deg 1.15; gpu vs reference psnr db 87.90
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
- **Pictures:** images/DEV-MIX-07_results.png

### Editor tools

#### TOOL-01: Tool Exposure

- **Status:** Pass, 553 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Exposure; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Exposure at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter overall
- **Actual:** Exposure works: brighter overall, 53.72 at the low end to 198.59 at the high end
- **Timings:** render low 312 ms; render mid 102 ms; render high 101 ms
- **Measured:** measure low 53.72; measure mid 167; measure high 199; rmse low vs source 80.20; rmse high vs source 86.94; mean luma source 125; mean luma mid 167; clip high mid pct 37.77; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 1.37
- **Remark:** At the high end 64% of the picture is clipped white
- **Remark:** Ran on the editor in 35 ms
- **Pictures:** images/TOOL-01_low_mid_high.png

#### TOOL-02: Tool Exposure (painted)

- **Status:** Pass, 298 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Exposure; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Exposure over the left half of the chart 3. Apply Exposure at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Exposure changes only the painted half
- **Actual:** Exposure painted at 100: change 87.5 inside, 0.00 outside
- **Timings:** render 217 ms
- **Measured:** change inside 87.54; change outside 0; render ms 90
- **Remark:** Ran on the editor in 90 ms
- **Pictures:** images/TOOL-02_before_after.png

#### TOOL-03: Tool Brightness

- **Status:** Pass, 508 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Brightness; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Brightness at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter overall
- **Actual:** Brightness works: brighter overall, 77.23 at the low end to 173.76 at the high end
- **Timings:** render low 231 ms; render mid 122 ms; render high 118 ms
- **Measured:** measure low 77.23; measure mid 150; measure high 174; rmse low vs source 53.26; rmse high vs source 53.01; mean luma source 125; mean luma mid 150; clip high mid pct 3.21; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.153
- **Remark:** Ran on the editor in 51 ms
- **Pictures:** images/TOOL-03_low_mid_high.png

#### TOOL-04: Tool Brightness (painted)

- **Status:** Pass, 233 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Brightness; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Brightness over the left half of the chart 3. Apply Brightness at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Brightness changes only the painted half
- **Actual:** Brightness painted at 100: change 51.7 inside, 0.00 outside
- **Timings:** render 202 ms
- **Measured:** change inside 51.74; change outside 0; render ms 56
- **Remark:** Ran on the editor in 56 ms
- **Pictures:** images/TOOL-04_before_after.png

#### TOOL-05: Tool Contrast

- **Status:** Pass, 471 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contrast; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Contrast at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more contrast
- **Actual:** Contrast works: more contrast, 40.55 at the low end to 88.78 at the high end
- **Timings:** render low 183 ms; render mid 131 ms; render high 121 ms
- **Measured:** measure low 40.55; measure mid 80.89; measure high 88.78; rmse low vs source 33.13; rmse high vs source 19.35; mean luma source 125; mean luma mid 126; clip high mid pct 0; clip low mid pct 0.190; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.137
- **Remark:** Ran on the editor in 53 ms
- **Pictures:** images/TOOL-05_low_mid_high.png

#### TOOL-06: Tool Contrast (painted)

- **Status:** Pass, 216 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contrast; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Contrast over the left half of the chart 3. Apply Contrast at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Contrast changes only the painted half
- **Actual:** Contrast painted at 100: change 22.8 inside, 0.00 outside
- **Timings:** render 182 ms
- **Measured:** change inside 22.79; change outside 0; render ms 59
- **Remark:** Ran on the editor in 59 ms
- **Pictures:** images/TOOL-06_before_after.png

#### TOOL-07: Tool Highlights

- **Status:** Pass, 672 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Highlights; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Highlights at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Highlights works: brighter in its tones, 142.84 at the low end to 244.87 at the high end
- **Timings:** render low 279 ms; render mid 178 ms; render high 168 ms
- **Measured:** measure low 143; measure mid 235; measure high 245; rmse low vs source 41.44; rmse high vs source 17.71; mean luma source 125; mean luma mid 131; clip high mid pct 10.20; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.86; skin hue drift mid deg 0.084
- **Remark:** Ran on the editor in 102 ms
- **Pictures:** images/TOOL-07_low_mid_high.png

#### TOOL-08: Tool Highlights (painted)

- **Status:** Pass, 231 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Highlights; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Highlights over the left half of the chart 3. Apply Highlights at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Highlights changes only the painted half
- **Actual:** Highlights painted at 100: change 23.4 inside, 0.00 outside
- **Timings:** render 199 ms
- **Measured:** change inside 23.36; change outside 0; render ms 80
- **Remark:** Ran on the editor in 80 ms
- **Pictures:** images/TOOL-08_before_after.png

#### TOOL-09: Tool Shadows

- **Status:** Pass, 659 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Shadows; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Shadows at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Shadows works: brighter in its tones, 22.57 at the low end to 57.02 at the high end
- **Timings:** render low 270 ms; render mid 166 ms; render high 181 ms
- **Measured:** measure low 22.57; measure mid 44.07; measure high 57.02; rmse low vs source 7.32; rmse high vs source 14.04; mean luma source 125; mean luma mid 128; clip high mid pct 0; clip low mid pct 0.032; ramp step source 1.00; ramp step mid 2; skin hue drift mid deg 0.001
- **Remark:** Ran on the editor in 113 ms
- **Pictures:** images/TOOL-09_low_mid_high.png

#### TOOL-10: Tool Shadows (painted)

- **Status:** Pass, 256 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Shadows; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Shadows over the left half of the chart 3. Apply Shadows at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Shadows changes only the painted half
- **Actual:** Shadows painted at 100: change 15.4 inside, 0.00 outside
- **Timings:** render 227 ms
- **Measured:** change inside 15.41; change outside 0; render ms 86
- **Remark:** Ran on the editor in 86 ms
- **Pictures:** images/TOOL-10_before_after.png

#### TOOL-11: Tool Whites

- **Status:** Pass, 442 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whites; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Whites at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Whites works: brighter in its tones, 180.43 at the low end to 251.21 at the high end
- **Timings:** render low 177 ms; render mid 108 ms; render high 112 ms
- **Measured:** measure low 180; measure mid 244; measure high 251; rmse low vs source 23.26; rmse high vs source 15.56; mean luma source 125; mean luma mid 130; clip high mid pct 10.20; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 2.00; skin hue drift mid deg 0.249
- **Remark:** Ran on the editor in 43 ms
- **Pictures:** images/TOOL-11_low_mid_high.png

#### TOOL-12: Tool Whites (painted)

- **Status:** Pass, 214 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whites; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Whites over the left half of the chart 3. Apply Whites at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Whites changes only the painted half
- **Actual:** Whites painted at 100: change 21.0 inside, 0.00 outside
- **Timings:** render 185 ms
- **Measured:** change inside 20.98; change outside 0; render ms 49
- **Remark:** Ran on the editor in 49 ms
- **Pictures:** images/TOOL-12_before_after.png

#### TOOL-13: Tool Blacks

- **Status:** Pass, 452 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Blacks; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Blacks at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets brighter in its tones
- **Actual:** Blacks works: brighter in its tones, 12.32 at the low end to 48.85 at the high end
- **Timings:** render low 181 ms; render mid 110 ms; render high 126 ms
- **Measured:** measure low 12.32; measure mid 39.10; measure high 48.85; rmse low vs source 10.24; rmse high vs source 10.53; mean luma source 125; mean luma mid 127; clip high mid pct 0; clip low mid pct 0; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.108
- **Remark:** Ran on the editor in 46 ms
- **Pictures:** images/TOOL-13_low_mid_high.png

#### TOOL-14: Tool Blacks (painted)

- **Status:** Pass, 224 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Blacks; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Blacks over the left half of the chart 3. Apply Blacks at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Blacks changes only the painted half
- **Actual:** Blacks painted at 100: change 8.1 inside, 0.00 outside
- **Timings:** render 196 ms
- **Measured:** change inside 8.08; change outside 0; render ms 49
- **Remark:** Ran on the editor in 49 ms
- **Pictures:** images/TOOL-14_before_after.png

#### TOOL-15: Tool Temperature

- **Status:** Pass, 385 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Temperature; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Temperature at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets warmer (more red than blue)
- **Actual:** Temperature works: warmer (more red than blue), -22.66 at the low end to 44.10 at the high end
- **Timings:** render low 161 ms; render mid 94 ms; render high 99 ms
- **Measured:** measure low -22.66; measure mid 27.62; measure high 44.10; rmse low vs source 17.03; rmse high vs source 17.25; mean luma source 125; mean luma mid 124; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21
- **Remark:** Ran on the editor in 29 ms
- **Pictures:** images/TOOL-15_low_mid_high.png

#### TOOL-16: Tool Temperature (painted)

- **Status:** Pass, 200 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Temperature; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Temperature over the left half of the chart 3. Apply Temperature at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Temperature changes only the painted half
- **Actual:** Temperature painted at 100: change 16.3 inside, 0.00 outside
- **Timings:** render 171 ms
- **Measured:** change inside 16.32; change outside 0; render ms 43
- **Remark:** Ran on the editor in 43 ms
- **Pictures:** images/TOOL-16_before_after.png

#### TOOL-17: Tool Tint

- **Status:** Pass, 378 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Tint; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Tint at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more magenta, less green
- **Actual:** Tint works: more magenta, less green, -31.59 at the low end to 18.84 at the high end
- **Timings:** render low 144 ms; render mid 102 ms; render high 99 ms
- **Measured:** measure low -31.59; measure mid 6.91; measure high 18.84; rmse low vs source 19.69; rmse high vs source 16.63; mean luma source 125; mean luma mid 124; clip high mid pct 4.85; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.21
- **Remark:** Ran on the editor in 29 ms
- **Pictures:** images/TOOL-17_low_mid_high.png

#### TOOL-18: Tool Tint (painted)

- **Status:** Pass, 197 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Tint; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Tint over the left half of the chart 3. Apply Tint at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Tint changes only the painted half
- **Actual:** Tint painted at 100: change 16.0 inside, 0.00 outside
- **Timings:** render 167 ms
- **Measured:** change inside 15.97; change outside 0; render ms 44
- **Remark:** Ran on the editor in 44 ms
- **Pictures:** images/TOOL-18_before_after.png

#### TOOL-19: Tool Vibrance

- **Status:** Pass, 563 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vibrance; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Vibrance at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets stronger colours
- **Actual:** Vibrance works: stronger colours, 0.03 at the low end to 0.29 at the high end
- **Timings:** render low 215 ms; render mid 165 ms; render high 153 ms
- **Measured:** measure low 0.032; measure mid 0.235; measure high 0.286; rmse low vs source 26.50; rmse high vs source 19.50; mean luma source 125; mean luma mid 124; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00
- **Remark:** Ran on the editor in 83 ms
- **Pictures:** images/TOOL-19_low_mid_high.png

#### TOOL-20: Tool Vibrance (painted)

- **Status:** Pass, 213 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vibrance; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Vibrance over the left half of the chart 3. Apply Vibrance at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Vibrance changes only the painted half
- **Actual:** Vibrance painted at 100: change 13.6 inside, 0.00 outside
- **Timings:** render 181 ms
- **Measured:** change inside 13.56; change outside 0; render ms 69
- **Remark:** Ran on the editor in 69 ms
- **Pictures:** images/TOOL-20_before_after.png

#### TOOL-21: Tool Saturation

- **Status:** Pass, 450 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Saturation; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Saturation at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets stronger colours
- **Actual:** Saturation works: stronger colours, 0.00 at the low end to 0.31 at the high end
- **Timings:** render low 183 ms; render mid 120 ms; render high 115 ms
- **Measured:** measure low 0; measure mid 0.272; measure high 0.310; rmse low vs source 30.50; rmse high vs source 22.72; mean luma source 125; mean luma mid 122; clip high mid pct 1.67; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00
- **Remark:** Ran on the editor in 47 ms
- **Pictures:** images/TOOL-21_low_mid_high.png

#### TOOL-22: Tool Saturation (painted)

- **Status:** Pass, 204 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Saturation; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Saturation over the left half of the chart 3. Apply Saturation at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Saturation changes only the painted half
- **Actual:** Saturation painted at 100: change 21.1 inside, 0.00 outside
- **Timings:** render 173 ms
- **Measured:** change inside 21.13; change outside 0; render ms 65
- **Remark:** Ran on the editor in 65 ms
- **Pictures:** images/TOOL-22_before_after.png

#### TOOL-23: Tool Texture

- **Status:** Pass, 582 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Texture; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Texture at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Texture works: more fine detail, 86.16 at the low end to 116.91 at the high end
- **Timings:** render low 289 ms; render mid 128 ms; render high 126 ms
- **Measured:** measure low 86.16; measure mid 114; measure high 117; rmse low vs source 2.14; rmse high vs source 11.46; mean luma source 125; mean luma mid 127; clip high mid pct 0.445; clip low mid pct 0.096; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.016
- **Remark:** Ran on the editor in 60 ms
- **Pictures:** images/TOOL-23_low_mid_high.png

#### TOOL-24: Tool Texture (painted)

- **Status:** Pass, 204 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Texture; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Texture over the left half of the chart 3. Apply Texture at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Texture changes only the painted half
- **Actual:** Texture painted at 100: change 17.9 inside, 0.00 outside
- **Timings:** render 174 ms
- **Measured:** change inside 17.94; change outside 0; render ms 63
- **Remark:** Ran on the editor in 63 ms
- **Pictures:** images/TOOL-24_before_after.png

#### TOOL-25: Tool Clarity

- **Status:** Pass, 644 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Clarity; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Clarity at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Clarity works: more fine detail, 86.24 at the low end to 90.08 at the high end
- **Timings:** render low 262 ms; render mid 177 ms; render high 169 ms
- **Measured:** measure low 86.24; measure mid 88.90; measure high 90.08; rmse low vs source 1.75; rmse high vs source 1.76; mean luma source 125; mean luma mid 125; clip high mid pct 0; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.011
- **Remark:** Ran on the editor in 102 ms
- **Pictures:** images/TOOL-25_low_mid_high.png

#### TOOL-26: Tool Clarity (painted)

- **Status:** Pass, 235 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Clarity; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Clarity over the left half of the chart 3. Apply Clarity at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Clarity changes only the painted half
- **Actual:** Clarity painted at 100: change 1.6 inside, 0.00 outside
- **Timings:** render 207 ms
- **Measured:** change inside 1.55; change outside 0; render ms 92
- **Remark:** Ran on the editor in 92 ms
- **Pictures:** images/TOOL-26_before_after.png

#### TOOL-27: Tool Dehaze

- **Status:** Pass, 524 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dehaze; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Dehaze at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more contrast
- **Actual:** Dehaze works: more contrast, 59.59 at the low end to 73.28 at the high end
- **Timings:** render low 218 ms; render mid 129 ms; render high 138 ms
- **Measured:** measure low 59.59; measure mid 75.47; measure high 73.28; rmse low vs source 36.55; rmse high vs source 59.37; mean luma source 125; mean luma mid 108; clip high mid pct 0.063; clip low mid pct 1.88; ramp step source 1.00; ramp step mid 1.79; skin hue drift mid deg 0.012
- **Remark:** Ran on the editor in 58 ms
- **Pictures:** images/TOOL-27_low_mid_high.png

#### TOOL-28: Tool Dehaze (painted)

- **Status:** Pass, 290 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dehaze; kind adjust; mode Manual; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Dehaze over the left half of the chart 3. Apply Dehaze at -100, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Dehaze changes only the painted half
- **Actual:** Dehaze painted at 100: change 41.4 inside, 0.00 outside
- **Timings:** render 251 ms
- **Measured:** change inside 41.41; change outside 0; render ms 120
- **Remark:** Ran on the editor in 120 ms
- **Pictures:** images/TOOL-28_before_after.png

#### TOOL-29: Tool Sharpen

- **Status:** Warning, 459 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Sharpen; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Sharpen at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more fine detail
- **Actual:** Sharpen works: more fine detail, 88.10 at the low end to 153.66 at the high end
- **Timings:** render low 113 ms; render mid 202 ms; render high 111 ms
- **Measured:** measure low 88.10; measure mid 151; measure high 154; rmse low vs source 0; rmse high vs source 17.17; mean luma source 125; mean luma mid 124; clip high mid pct 8.73; clip low mid pct 8.95; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.256
- **Problem:** Clips 9% more highlights at half strength
- **Remark:** Ran on the editor in 42 ms
- **Pictures:** images/TOOL-29_low_mid_high.png

#### TOOL-30: Tool Sharpen (painted)

- **Status:** Pass, 201 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Sharpen; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Sharpen over the left half of the chart 3. Apply Sharpen at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Sharpen changes only the painted half
- **Actual:** Sharpen painted at 60: change 27.0 inside, 0.00 outside
- **Timings:** render 171 ms
- **Measured:** change inside 26.95; change outside 0; render ms 50
- **Remark:** Ran on the editor in 50 ms
- **Pictures:** images/TOOL-30_before_after.png

#### TOOL-31: Tool Noise

- **Status:** Pass, 354 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Noise; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Noise at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets less noise in the noisy patch
- **Actual:** Noise works: less noise in the noisy patch, -8.15 at the low end to -3.92 at the high end
- **Timings:** render low 114 ms; render mid 108 ms; render high 93 ms
- **Measured:** measure low -8.15; measure mid -6.73; measure high -3.92; rmse low vs source 0; rmse high vs source 2.28; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.093; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0
- **Remark:** Ran on the editor in 27 ms
- **Pictures:** images/TOOL-31_low_mid_high.png

#### TOOL-32: Tool Noise (painted)

- **Status:** Fail, 182 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Noise; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Noise over the left half of the chart 3. Apply Noise at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Noise changes only the painted half
- **Actual:** Noise painted at 60: change 0.8 inside, 0.00 outside
- **Timings:** render 153 ms
- **Measured:** change inside 0.802; change outside 0; render ms 51
- **Problem:** The painted area hardly changed (RMSE 0.80)
- **Remark:** Ran on the editor in 51 ms
- **Pictures:** images/TOOL-32_before_after.png

#### TOOL-33: Tool Colour noise

- **Status:** Pass, 407 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Colour noise; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Colour noise at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets less colour noise in the noisy patch
- **Actual:** Colour noise works: less colour noise in the noisy patch, -5.22 at the low end to -1.33 at the high end
- **Timings:** render low 110 ms; render mid 141 ms; render high 116 ms
- **Measured:** measure low -5.22; measure mid -3.00; measure high -1.33; rmse low vs source 0; rmse high vs source 1.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00; skin hue drift mid deg 0.042
- **Remark:** Ran on the editor in 50 ms
- **Pictures:** images/TOOL-33_low_mid_high.png

#### TOOL-34: Tool Colour noise (painted)

- **Status:** Fail, 207 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Colour noise; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Colour noise over the left half of the chart 3. Apply Colour noise at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Colour noise changes only the painted half
- **Actual:** Colour noise painted at 60: change 1.0 inside, 0.00 outside
- **Timings:** render 168 ms
- **Measured:** change inside 1.02; change outside 0; render ms 54
- **Problem:** The painted area hardly changed (RMSE 1.02)
- **Remark:** Ran on the editor in 54 ms
- **Pictures:** images/TOOL-34_before_after.png

#### TOOL-35: Tool Vignette

- **Status:** Pass, 497 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Vignette; kind adjust; mode Auto; range -100 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Vignette at -100, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets lighter corners
- **Actual:** Vignette works: lighter corners, 62.81 at the low end to 112.44 at the high end
- **Timings:** render low 228 ms; render mid 113 ms; render high 113 ms
- **Measured:** measure low 62.81; measure mid 106; measure high 112; rmse low vs source 20.06; rmse high vs source 11.91; mean luma source 125; mean luma mid 128; clip high mid pct 1.22; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.31; skin hue drift mid deg 0.004
- **Remark:** Ran on the editor in 47 ms
- **Pictures:** images/TOOL-35_low_mid_high.png

#### TOOL-36: Tool Grain

- **Status:** Pass, 380 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Grain; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Grain at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets more grain on the flat grey patch
- **Actual:** Grain works: more grain on the flat grey patch, 0.00 at the low end to 4.51 at the high end
- **Timings:** render low 103 ms; render mid 118 ms; render high 116 ms
- **Measured:** measure low 0; measure mid 2.28; measure high 4.51; rmse low vs source 0; rmse high vs source 3.67; mean luma source 125; mean luma mid 125; clip high mid pct 0.149; clip low mid pct 0.086; ramp step source 1.00; ramp step mid 2.14; skin hue drift mid deg 0.000
- **Remark:** Ran on the editor in 45 ms
- **Pictures:** images/TOOL-36_low_mid_high.png

#### TOOL-37: Tool Defringe

- **Status:** Pass, 375 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Defringe; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Defringe at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Defringe changed the chart (change 3.82)
- **Timings:** render low 98 ms; render mid 136 ms; render high 98 ms
- **Measured:** measure low 0; measure mid 1.91; measure high 3.82; rmse low vs source 0; rmse high vs source 3.82; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00
- **Remark:** Ran on the editor in 31 ms
- **Pictures:** images/TOOL-37_low_mid_high.png

#### TOOL-38: Tool Defringe (painted)

- **Status:** Fail, 191 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Defringe; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Defringe over the left half of the chart 3. Apply Defringe at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Defringe changes only the painted half
- **Actual:** Defringe painted at 60: change 1.0 inside, 0.00 outside
- **Timings:** render 161 ms
- **Measured:** change inside 0.989; change outside 0; render ms 52
- **Problem:** The painted area hardly changed (RMSE 0.99)
- **Remark:** Ran on the editor in 52 ms
- **Pictures:** images/TOOL-38_before_after.png

#### TOOL-39: Tool Halation

- **Status:** Warning, 407 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Halation; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Halation at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Halation changed the chart (change 9.91)
- **Timings:** render low 144 ms; render mid 115 ms; render high 106 ms
- **Measured:** measure low 0; measure mid 6.52; measure high 9.91; rmse low vs source 0; rmse high vs source 9.91; mean luma source 125; mean luma mid 126; clip high mid pct 9.75; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.93
- **Problem:** Clips 10% more highlights at half strength
- **Remark:** Ran on the editor in 35 ms
- **Pictures:** images/TOOL-39_low_mid_high.png

#### TOOL-40: Tool Moiré

- **Status:** Pass, 385 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Moiré; kind adjust; mode Auto; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Apply Moiré at 0, 50 and 100 3. Measure the change and time it
- **Expected:** Going up, the picture gets a change where the chart has something for it to work on
- **Actual:** Moiré changed the chart (change 3.44)
- **Timings:** render low 137 ms; render mid 103 ms; render high 101 ms
- **Measured:** measure low 0; measure mid 1.79; measure high 3.44; rmse low vs source 0; rmse high vs source 3.44; mean luma source 125; mean luma mid 125; clip high mid pct 0.063; clip low mid pct 0.095; ramp step source 1.00; ramp step mid 1.00
- **Remark:** Ran on the editor in 33 ms
- **Pictures:** images/TOOL-40_low_mid_high.png

#### TOOL-41: Tool Moiré (painted)

- **Status:** Pass, 207 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Moiré; kind adjust; mode Manual; range 0 to 100
- **Steps:** 1. Open the test chart in the editor 2. Paint Moiré over the left half of the chart 3. Apply Moiré at 0, 50 and 100 4. Measure the change inside and outside the painted half, and time it
- **Expected:** Moiré changes only the painted half
- **Actual:** Moiré painted at 60: change 1.5 inside, 0.00 outside
- **Timings:** render 180 ms
- **Measured:** change inside 1.50; change outside 0; render ms 45
- **Remark:** Ran on the editor in 45 ms
- **Pictures:** images/TOOL-41_before_after.png

### Portrait tools

#### POR-01: Smooth (Auto)

- **Status:** Pass, 476 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Smooth; kind portrait; mode Auto; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Smooth at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Smooth changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Smooth at 55 on 1 face(s): change 0.5, background 0.00
- **Timings:** render 453 ms
- **Measured:** change 0.547; background change 0; faces 1; render ms 204
- **Remark:** Ran on the editor in 204 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-01_before_after.png

#### POR-02: Smooth (Manual)

- **Status:** Pass, 572 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Smooth; kind portrait; mode Manual; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Smooth at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Smooth changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Smooth painted at 60: change 4.7 inside, 0.00 outside
- **Timings:** render 522 ms
- **Measured:** change inside 4.69; change outside 0; render ms 284
- **Remark:** Ran on the editor in 284 ms
- **Pictures:** images/POR-02_before_after.png

#### POR-03: Acne (Auto)

- **Status:** Fail, 445 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Acne; kind portrait; mode Auto; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Acne at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Acne changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Acne at 70 on 1 face(s): change 0.0, background 0.00
- **Timings:** render 419 ms
- **Measured:** change 0; background change 0; faces 1; render ms 162
- **Problem:** The face hardly changed (RMSE 0.00)
- **Remark:** Ran on the editor in 162 ms
- **Remark:** 1 of 1 faces, No spots found on this face
- **Pictures:** images/POR-03_before_after.png

#### POR-04: Acne (Manual)

- **Status:** Fail, 811 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Acne; kind portrait; mode Manual; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Acne at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Acne changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Acne painted at 70: change 0.0 inside, 0.00 outside
- **Timings:** render 768 ms
- **Measured:** change inside 0; change outside 0; render ms 519
- **Problem:** The painted area hardly changed (RMSE 0.00)
- **Remark:** Ran on the editor in 519 ms
- **Pictures:** images/POR-04_before_after.png

#### POR-05: Skin tone (Auto)

- **Status:** Fail, 383 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Skin tone; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Skin tone at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Skin tone changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Skin tone at 50 on 1 face(s): change 0.3, background 0.00
- **Timings:** render 359 ms
- **Measured:** change 0.269; background change 0; faces 1; render ms 88
- **Problem:** The face hardly changed (RMSE 0.27)
- **Remark:** Ran on the editor in 88 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-05_before_after.png

#### POR-06: Skin tone (Manual)

- **Status:** Pass, 473 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Skin tone; kind portrait; mode Manual; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Skin tone at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Skin tone changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Skin tone painted at 60: change 2.6 inside, 0.00 outside
- **Timings:** render 423 ms
- **Measured:** change inside 2.57; change outside 0; render ms 187
- **Remark:** Ran on the editor in 187 ms
- **Pictures:** images/POR-06_before_after.png

#### POR-07: Redness (Auto)

- **Status:** Pass, 328 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Redness; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Redness at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Redness changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Redness at 50 on 1 face(s): change 0.4, background 0.00
- **Timings:** render 297 ms
- **Measured:** change 0.409; background change 0; faces 1; render ms 54
- **Remark:** Ran on the editor in 54 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-07_before_after.png

#### POR-08: Redness (Manual)

- **Status:** Pass, 456 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Redness; kind portrait; mode Manual; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Redness at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Redness changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Redness painted at 60: change 2.5 inside, 0.00 outside
- **Timings:** render 408 ms
- **Measured:** change inside 2.52; change outside 0; render ms 155
- **Remark:** Ran on the editor in 155 ms
- **Pictures:** images/POR-08_before_after.png

#### POR-09: Dark circles (Auto)

- **Status:** Fail, 306 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dark circles; kind portrait; mode Auto; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Dark circles at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Dark circles changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Dark circles at 55 on 1 face(s): change 0.3, background 0.00
- **Timings:** render 283 ms
- **Measured:** change 0.300; background change 0; faces 1; render ms 42
- **Problem:** The face hardly changed (RMSE 0.30)
- **Remark:** Ran on the editor in 42 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-09_before_after.png

#### POR-10: Dark circles (Manual)

- **Status:** Pass, 424 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Dark circles; kind portrait; mode Manual; intensity 55%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Dark circles at 55% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Dark circles changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Dark circles painted at 60: change 44.6 inside, 0.00 outside
- **Timings:** render 377 ms
- **Measured:** change inside 44.61; change outside 0; render ms 120
- **Remark:** Ran on the editor in 120 ms
- **Pictures:** images/POR-10_before_after.png

#### POR-11: Whiten (Auto)

- **Status:** Fail, 290 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whiten; kind portrait; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Whiten at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Whiten changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Whiten at 45 on 1 face(s): change 0.1, background 0.00
- **Timings:** render 261 ms
- **Measured:** change 0.145; background change 0; faces 1; render ms 16
- **Problem:** The face hardly changed (RMSE 0.14)
- **Remark:** Ran on the editor in 16 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-11_before_after.png

#### POR-12: Whiten (Manual)

- **Status:** Pass, 358 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Whiten; kind portrait; mode Manual; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Whiten at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Whiten changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Whiten painted at 60: change 6.1 inside, 0.00 outside
- **Timings:** render 307 ms
- **Measured:** change inside 6.14; change outside 0; render ms 54
- **Remark:** Ran on the editor in 54 ms
- **Pictures:** images/POR-12_before_after.png

#### POR-13: Eyes (Auto)

- **Status:** Fail, 303 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eyes; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Eyes at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eyes changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eyes at 40 on 1 face(s): change 0.1, background 0.00
- **Timings:** render 280 ms
- **Measured:** change 0.057; background change 0; faces 1; render ms 26
- **Problem:** The face hardly changed (RMSE 0.06)
- **Remark:** Ran on the editor in 26 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-13_before_after.png

#### POR-14: Eyes (Manual)

- **Status:** Pass, 379 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eyes; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Eyes at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eyes changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eyes painted at 60: change 3.5 inside, 0.00 outside
- **Timings:** render 331 ms
- **Measured:** change inside 3.52; change outside 0; render ms 83
- **Remark:** Ran on the editor in 83 ms
- **Pictures:** images/POR-14_before_after.png

#### POR-15: Eye size (Auto)

- **Status:** Fail, 285 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Eye size; kind reshape; mode Auto; intensity 30%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Eye size at 30% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Eye size changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Eye size at 30 on 1 face(s): change 0.2, background 0.00
- **Timings:** render 262 ms
- **Measured:** change 0.215; background change 0; faces 1; render ms 16
- **Problem:** The face hardly changed (RMSE 0.21)
- **Remark:** Ran on the editor in 16 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-15_before_after.png

#### POR-16: Slim (Auto)

- **Status:** Pass, 405 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Slim; kind reshape; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Slim at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Slim changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Slim at 35 on 1 face(s): change 1.1, background 0.00
- **Timings:** render 381 ms
- **Measured:** change 1.07; background change 0; faces 1; render ms 139
- **Remark:** Ran on the editor in 139 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-16_before_after.png

#### POR-17: Slim (Manual)

- **Status:** Pass, 361 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Slim; kind reshape; mode Manual; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Slim at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Slim changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Slim painted at 60: change 60.3 inside, 0.00 outside
- **Timings:** render 314 ms
- **Measured:** change inside 60.26; change outside 0; render ms 63
- **Remark:** Ran on the editor in 63 ms
- **Pictures:** images/POR-17_before_after.png

#### POR-18: Face light (Auto)

- **Status:** Pass, 324 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Face light; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Face light at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Face light changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Face light at 40 on 1 face(s): change 1.4, background 0.00
- **Timings:** render 301 ms
- **Measured:** change 1.39; background change 0; faces 1; render ms 59
- **Remark:** Ran on the editor in 59 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-18_before_after.png

#### POR-19: Face light (Manual)

- **Status:** Pass, 388 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Face light; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Face light at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Face light changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Face light painted at 60: change 10.6 inside, 0.00 outside
- **Timings:** render 337 ms
- **Measured:** change inside 10.63; change outside 0; render ms 85
- **Remark:** Ran on the editor in 85 ms
- **Pictures:** images/POR-19_before_after.png

#### POR-20: Contour (Auto)

- **Status:** Fail, 326 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Contour; kind portrait; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Contour at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Contour changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Contour at 35 on 1 face(s): change 0.2, background 0.00
- **Timings:** render 302 ms
- **Measured:** change 0.224; background change 0; faces 1; render ms 47
- **Problem:** The face hardly changed (RMSE 0.22)
- **Remark:** Ran on the editor in 47 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-20_before_after.png

#### POR-21: Retouch (Auto)

- **Status:** Pass, 475 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Retouch; kind portrait; mode Auto; intensity 70%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Retouch at 70% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Retouch changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Retouch at 70 on 1 face(s): change 0.7, background 0.00
- **Timings:** render 453 ms
- **Measured:** change 0.652; background change 0; faces 1; render ms 199
- **Remark:** Ran on the editor in 199 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-21_before_after.png

#### POR-22: Makeup (Auto)

- **Status:** Fail, 332 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Makeup; kind portrait; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Makeup at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Makeup changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Makeup at 45 on 1 face(s): change 0.2, background 0.00
- **Timings:** render 309 ms
- **Measured:** change 0.168; background change 0; faces 1; render ms 70
- **Problem:** The face hardly changed (RMSE 0.17)
- **Remark:** Ran on the editor in 70 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-22_before_after.png

#### POR-23: Teeth fix (Auto)

- **Status:** Fail, 317 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Teeth fix; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Teeth fix at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Teeth fix changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Teeth fix at 50 on 1 face(s): change 0.2, background 0.00
- **Timings:** render 283 ms
- **Measured:** change 0.154; background change 0; faces 1; render ms 33
- **Problem:** The face hardly changed (RMSE 0.15)
- **Remark:** Ran on the editor in 33 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-23_before_after.png

#### POR-24: Hair (Auto)

- **Status:** Fail, 370 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Hair; kind portrait; mode Auto; intensity 50%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Hair at 50% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Hair changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Hair at 50 on 1 face(s): change 0.1, background 0.00
- **Timings:** render 348 ms
- **Measured:** change 0.074; background change 0; faces 1; render ms 100
- **Problem:** The face hardly changed (RMSE 0.07)
- **Remark:** Ran on the editor in 100 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-24_before_after.png

#### POR-25: Firm (Auto)

- **Status:** Pass, 342 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Firm; kind reshape; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Firm at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Firm changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Firm at 40 on 1 face(s): change 0.5, background 0.00
- **Timings:** render 320 ms
- **Measured:** change 0.475; background change 0; faces 1; render ms 82
- **Remark:** Ran on the editor in 82 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-25_before_after.png

#### POR-26: Chin (Auto)

- **Status:** Pass, 331 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Chin; kind reshape; mode Auto; intensity 45%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Chin at 45% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Chin changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Chin at 45 on 1 face(s): change 1.8, background 0.00
- **Timings:** render 307 ms
- **Measured:** change 1.81; background change 0; faces 1; render ms 70
- **Remark:** Ran on the editor in 70 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-26_before_after.png

#### POR-27: Nose (Auto)

- **Status:** Fail, 295 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Nose; kind reshape; mode Auto; intensity 35%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Nose at 35% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Nose changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Nose at 35 on 1 face(s): change 0.2, background 0.00
- **Timings:** render 270 ms
- **Measured:** change 0.159; background change 0; faces 1; render ms 31
- **Problem:** The face hardly changed (RMSE 0.16)
- **Remark:** Ran on the editor in 31 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-27_before_after.png

#### POR-28: Volume (Auto)

- **Status:** Pass, 410 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Volume; kind reshape; mode Auto; intensity 0%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Volume at 0% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Volume changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Volume at 50 on 1 face(s): change 0.8, background 0.00
- **Timings:** render 386 ms
- **Measured:** change 0.805; background change 0; faces 1; render ms 62
- **Remark:** Ran on the editor in 62 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-28_before_after.png

#### POR-29: Head (Auto)

- **Status:** Pass, 385 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Head; kind reshape; mode Auto; intensity 0%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Head at 0% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Head changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Head at 50 on 1 face(s): change 9.3, background 0.00
- **Timings:** render 357 ms
- **Measured:** change 9.32; background change 0; faces 1; render ms 105
- **Remark:** Ran on the editor in 105 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-29_before_after.png

#### POR-30: Relight (Auto)

- **Status:** Pass, 3400 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Relight; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Relight at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Relight changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Relight at 50 on 1 face(s): change 2.6, background 0.00
- **Timings:** render 3376 ms
- **Measured:** change 2.64; background change 0; faces 1; render ms 3113
- **Remark:** Ran on the editor in 3113 ms
- **Remark:** 1 of 1 faces
- **Pictures:** images/POR-30_before_after.png

#### POR-31: Body (Auto)

- **Status:** Fail, 245 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Body; kind portrait; mode Auto; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Find the face 3. Apply Body at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Body changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Body was left out by the editor: Paint over the part to slim
- **Timings:** render 244 ms
- **Problem:** Paint over the part to slim

#### POR-32: Body (Manual)

- **Status:** Pass, 453 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Body; kind portrait; mode Manual; intensity 40%
- **Steps:** 1. Open the portrait sample in the editor 2. Paint a stroke over the cheek 3. Apply Body at 40% 4. Measure the change inside and outside the face, the identity check, and the time
- **Expected:** Body changes the face (or the painted area) naturally and leaves the rest of the photo alone
- **Actual:** Body painted at 60: change 30.8 inside, 0.00 outside
- **Timings:** render 398 ms
- **Measured:** change inside 30.79; change outside 0; render ms 155
- **Remark:** Ran on the editor in 155 ms
- **Pictures:** images/POR-32_before_after.png

### AI tools

#### AI-01: AI tool AI denoise

- **Status:** Skipped, 1 ms
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI denoise; kind AI; model DENOISE
- **Steps:** 1. Check the model for AI denoise is on the phone (it is never downloaded by the test) 2. Apply AI denoise to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI denoise runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI denoise model is not on this phone
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-02: AI tool AI 2x detail

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI 2x detail; kind AI; model SUPER_RESOLUTION_2X
- **Steps:** 1. Check the model for AI 2x detail is on the phone (it is never downloaded by the test) 2. Apply AI 2x detail to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI 2x detail runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI 2x detail model is not on this phone
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-03: AI tool AI 4x detail

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI 4x detail; kind AI; model SUPER_RESOLUTION_4X
- **Steps:** 1. Check the model for AI 4x detail is on the phone (it is never downloaded by the test) 2. Apply AI 4x detail to the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI 4x detail runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI 4x detail model is not on this phone
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-04: AI tool AI eraser

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P2 minor
- **Config:** tool AI eraser; kind AI; model INPAINT
- **Steps:** 1. Check the model for AI eraser is on the phone (it is never downloaded by the test) 2. Paint a stroke over a small object on the sample photo 3. Measure the change, time it and note which backend ran it
- **Expected:** AI eraser runs and improves the photo; skipped when its model is not downloaded
- **Actual:** The AI eraser model is not on this phone
- **Remark:** Download it in the editor's AI tools to include this case; the self-test never downloads models

#### AI-05: Heal (built in)

- **Status:** Pass, 617 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Heal; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Paint a stroke over a small detail 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The painted detail is removed cleanly and the rest stays the same
- **Actual:** Heal painted at 100: change 72.7 inside, 0.00 outside
- **Timings:** render 563 ms
- **Measured:** change inside 72.74; change outside 0; render ms 343
- **Remark:** Ran on the editor in 343 ms
- **Pictures:** images/AI-05_before_after.png

#### AI-06: Remove (built in)

- **Status:** Pass, 742 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Remove; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Paint a stroke over a small detail 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The painted detail is removed cleanly and the rest stays the same
- **Actual:** Remove painted at 100: change 75.6 inside, 0.00 outside
- **Timings:** render 687 ms
- **Measured:** change inside 75.64; change outside 0; render ms 511
- **Remark:** Ran on the editor in 511 ms
- **Pictures:** images/AI-06_before_after.png

#### AI-07: Lens blur (built in)

- **Status:** Fail, 939 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** tool Lens blur; kind built in
- **Steps:** 1. Open the object sample in the editor 2. Apply Lens blur 3. Measure the change in the painted area and outside it, and the time
- **Expected:** The background gets softer and the subject stays sharp
- **Actual:** Lens blur was left out by the editor: Couldn't find the subject
- **Timings:** render 937 ms
- **Problem:** Couldn't find the subject

### Saving and export

#### EXP-01: Save as JPEG 95

- **Status:** Pass, 454 ms
- **Kind:** Image quality; severity if it fails: P1 major
- **Config:** format JPEG 95; quality 95; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as JPEG 95 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** JPEG 95: 1.0 MB in 115 ms, decoded in 72 ms, 47.9 dB
- **Timings:** encode 115 ms; decode 72 ms
- **Measured:** bytes 1013618; megabytes 0.967; encode ms 115; decode ms 72; psnr db 47.86
- **Remark:** Tried on a 512 x 341 photo

#### EXP-02: Save as JPEG 80

- **Status:** Pass, 348 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format JPEG 80; quality 80; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as JPEG 80 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** JPEG 80: 0.4 MB in 99 ms, decoded in 62 ms, 44.9 dB
- **Timings:** encode 99 ms; decode 62 ms
- **Measured:** bytes 410881; megabytes 0.392; encode ms 99; decode ms 62; psnr db 44.90
- **Remark:** Tried on a 512 x 341 photo

#### EXP-03: Save as PNG

- **Status:** Warning, 2581 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format PNG; quality 100; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as PNG 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** PNG: 4.6 MB in 2276 ms, decoded in 111 ms, 99.0 dB
- **Timings:** encode 2276 ms; decode 111 ms
- **Measured:** bytes 4810464; megabytes 4.59; encode ms 2276; decode ms 111; psnr db 99
- **Problem:** Saving took 2276 ms (aim under 1500 ms)
- **Remark:** Tried on a 512 x 341 photo

#### EXP-04: Save as WEBP lossless

- **Status:** Warning, 3235 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format WEBP lossless; quality 100; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as WEBP lossless 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** WEBP lossless: 3.8 MB in 2909 ms, decoded in 154 ms, 99.0 dB
- **Timings:** encode 2909 ms; decode 154 ms
- **Measured:** bytes 3963736; megabytes 3.78; encode ms 2909; decode ms 154; psnr db 99
- **Problem:** Saving took 2909 ms (aim under 1500 ms)
- **Remark:** Tried on a 512 x 341 photo

#### EXP-05: Save as WEBP 90

- **Status:** Pass, 1117 ms
- **Kind:** Image quality; severity if it fails: P2 minor
- **Config:** format WEBP 90; quality 90; size 4000 x 3000
- **Steps:** 1. Encode a 12 MP edited photo as WEBP 90 2. Decode it back 3. Compare with the original, and time both
- **Expected:** Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact
- **Actual:** WEBP 90: 0.3 MB in 852 ms, decoded in 72 ms, 44.6 dB
- **Timings:** encode 852 ms; decode 72 ms
- **Measured:** bytes 307704; megabytes 0.293; encode ms 852; decode ms 72; psnr db 44.64
- **Remark:** Tried on a 512 x 341 photo

### Engine and speed

#### ENG-01: Editor runs on the graphics chip

- **Status:** Pass, 559 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Steps:** 1. Start the develop engine 2. Run its own check of the GPU against the CPU reference
- **Expected:** The editor runs on the GPU and matches the reference
- **Actual:** GPU (Android Emulator OpenGL ES Translator (Google SwiftShader) / OpenGL ES 3.0 (OpenGL ES 3.0 SwiftShader 4.0.0.1)); matches the reference at 91.9 dB
- **Measured:** gpu 1; reference psnr db 91.88
- **Pictures:** images/ENG-01_engine_reference.png

#### ENG-02: Full-size develop speed

- **Status:** Warning, 4724 ms
- **Kind:** Performance; severity if it fails: P1 major
- **Config:** size 4000 x 3000
- **Steps:** 1. Develop a 12 MP picture with a typical edit at full size 2. Time it and note the memory used
- **Expected:** Under 2.5 s for 12 MP; no out-of-memory
- **Actual:** 12 MP develop: 2654 ms
- **Timings:** develop 12mp 2654 ms
- **Measured:** ms 2654; target ms 2500; limit ms 5000; memory growth mb -0.394
- **Problem:** 2654 ms; aim under 2500 ms
- **Remark:** Memory grew by -0 MB

#### ENG-03: Same edit, same result

- **Status:** Pass, 419 ms
- **Kind:** Functional; severity if it fails: P2 minor
- **Steps:** 1. Render the same edit twice 2. Compare the two results pixel by pixel
- **Expected:** Both results are identical (or within 1 level)
- **Actual:** The two renders differ by at most 0 levels
- **Measured:** max difference 0

#### ENG-04: Memory stays steady

- **Status:** Pass, 28618 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Note the memory used 2. Render 20 edits in a row 3. Note the memory again
- **Expected:** Memory grows by less than 64 MB over 20 edits (no leak)
- **Actual:** Memory grew by 2 MB over 20 edits
- **Measured:** memory growth mb 1.94

#### ENG-05: Slider preview speed

- **Status:** Fail, 29535 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Steps:** 1. Render 30 slider changes at preview size (about 1.5 MP) 2. Time each one
- **Expected:** Under 120 ms each on average
- **Actual:** Slider preview render: 429 ms
- **Timings:** first 464 ms; slowest 468 ms
- **Measured:** ms 429; target ms 120; limit ms 400; average ms 429; slowest ms 468
- **Problem:** 429 ms is over the 400 ms limit

### User experience

#### UX-CAM-OPEN: Camera opens quickly

- **Status:** Pass, 1462 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Camera; check opens quickly
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 706 ms
- **Timings:** open 706 ms
- **Measured:** elements 28; tap targets 19; open ms 706

#### UX-CAM-TAP: Camera tap targets are big enough

- **Status:** Fail, 730 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Camera; check tap targets are big enough
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 19 tap targets, 4 under 48 dp
- **Timings:** open 156 ms
- **Measured:** elements 28; tap targets 19; small targets 4; smallest target dp 29.71; shutter x share 0.500; shutter y share 0.832; entry gallery 1; entry settings 0; entry switch camera 1; entry modes 1; entry looks 1; entry presets 1
- **Problem:** "Show looks" is 36 x 36 dp
- **Problem:** "Preset Night" is 30 x 36 dp
- **Problem:** "Preset Kids & pets" is 30 x 36 dp
- **Problem:** "More modes" is 40 x 40 dp

#### UX-CAM-NAME: Camera every control has a name

- **Status:** Pass, 1009 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check every control has a name
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 19 of 19 tap targets have a name
- **Timings:** open 449 ms
- **Measured:** elements 28; tap targets 19; unnamed targets 0

#### UX-CAM-TEXT: Camera text fits

- **Status:** Pass, 812 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check text fits
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 9 texts, 0 cut off
- **Timings:** open 212 ms
- **Measured:** elements 28; tap targets 19; texts 9; cut texts 0

#### UX-CAM-SIZE: Camera text is readable

- **Status:** Pass, 1559 ms
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Camera; check text is readable
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 8 texts measured, 0 under 11 sp
- **Timings:** open 1039 ms
- **Measured:** elements 27; tap targets 19; smallest text sp 12; tiny texts 0

#### UX-CAM-CONTRAST: Camera text has enough contrast

- **Status:** Pass, 820 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check text has enough contrast
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 8 texts sampled, 0 below the contrast they need
- **Timings:** open 368 ms
- **Measured:** elements 27; tap targets 19; lowest contrast 7.06; low contrast texts 0
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-CAM-BOUNDS: Camera nothing is off screen

- **Status:** Pass, 856 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Camera; check nothing is off screen
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 1 under a system bar
- **Timings:** open 403 ms
- **Measured:** elements 27; tap targets 19; off screen 0; under system bars 1
- **Remark:** "Show looks" reaches under a system bar

#### UX-CAM-OVERLAP: Camera controls do not overlap

- **Status:** Warning, 935 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Camera; check controls do not overlap
- **Steps:** 1. Open the Camera screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 1 pairs of overlapping tap targets
- **Timings:** open 311 ms
- **Measured:** elements 27; tap targets 19; overlapping pairs 1
- **Problem:** "Preset Daily. Show presets" overlaps "Preset strength 100%"

#### UX-SET-OPEN: Settings opens quickly

- **Status:** Pass, 926 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Settings; check opens quickly
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 448 ms
- **Timings:** open 448 ms
- **Measured:** elements 32; tap targets 12; open ms 448

#### UX-SET-TAP: Settings tap targets are big enough

- **Status:** Warning, 660 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Settings; check tap targets are big enough
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 12 tap targets, 1 under 48 dp
- **Timings:** open 187 ms
- **Measured:** elements 32; tap targets 12; small targets 1; smallest target dp 6.48
- **Problem:** "Capture priority Best quality: the camer" is 379 x 6 dp

#### UX-SET-NAME: Settings every control has a name

- **Status:** Pass, 638 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check every control has a name
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 12 of 12 tap targets have a name
- **Timings:** open 189 ms
- **Measured:** elements 32; tap targets 12; unnamed targets 0

#### UX-SET-TEXT: Settings text fits

- **Status:** Pass, 631 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check text fits
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 20 texts, 0 cut off
- **Timings:** open 183 ms
- **Measured:** elements 32; tap targets 12; texts 20; cut texts 0

#### UX-SET-SIZE: Settings text is readable

- **Status:** Pass, 643 ms
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Settings; check text is readable
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 20 texts measured, 0 under 11 sp
- **Timings:** open 188 ms
- **Measured:** elements 32; tap targets 12; smallest text sp 13; tiny texts 0

#### UX-SET-CONTRAST: Settings text has enough contrast

- **Status:** Warning, 644 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check text has enough contrast
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 20 texts sampled, 1 below the contrast they need
- **Timings:** open 190 ms
- **Measured:** elements 32; tap targets 12; lowest contrast 2.25; low contrast texts 1
- **Problem:** "Needs a camera with separate l" has contrast 2.2:1
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-SET-BOUNDS: Settings nothing is off screen

- **Status:** Pass, 492 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Settings; check nothing is off screen
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 30 ms
- **Measured:** elements 32; tap targets 12; off screen 0; under system bars 0

#### UX-SET-OVERLAP: Settings controls do not overlap

- **Status:** Pass, 653 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Settings; check controls do not overlap
- **Steps:** 1. Open the Settings screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 183 ms
- **Measured:** elements 32; tap targets 12; overlapping pairs 0

#### UX-EDI-OPEN: Editor opens quickly

- **Status:** Pass, 1299 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Editor; check opens quickly
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 718 ms
- **Timings:** open 718 ms
- **Measured:** elements 48; tap targets 24; open ms 718

#### UX-EDI-TAP: Editor tap targets are big enough

- **Status:** Warning, 5601 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Editor; check tap targets are big enough
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 24 tap targets, 3 under 48 dp
- **Timings:** open 5228 ms
- **Measured:** elements 48; tap targets 24; small targets 3; smallest target dp 9.90
- **Problem:** "Save" is 77 x 44 dp
- **Problem:** "Auto, Enhance and Smart retouch" is 10 x 84 dp
- **Problem:** "0.00" is 54 x 22 dp

#### UX-EDI-NAME: Editor every control has a name

- **Status:** Pass, 1285 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check every control has a name
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 26 of 26 tap targets have a name
- **Timings:** open 852 ms
- **Measured:** elements 50; tap targets 26; unnamed targets 0

#### UX-EDI-TEXT: Editor text fits

- **Status:** Pass, 570 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check text fits
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 25 texts, 0 cut off
- **Timings:** open 189 ms
- **Measured:** elements 48; tap targets 24; texts 25; cut texts 0

#### UX-EDI-SIZE: Editor text is readable

- **Status:** Pass, 947 ms
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Editor; check text is readable
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 25 texts measured, 0 under 11 sp
- **Timings:** open 547 ms
- **Measured:** elements 50; tap targets 26; smallest text sp 11; tiny texts 0

#### UX-EDI-CONTRAST: Editor text has enough contrast

- **Status:** Warning, 622 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check text has enough contrast
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 25 texts sampled, 22 below the contrast they need
- **Timings:** open 223 ms
- **Measured:** elements 48; tap targets 24; lowest contrast 1.42; low contrast texts 22
- **Problem:** "Save" has contrast 3.6:1
- **Problem:** "Light" has contrast 3.7:1
- **Problem:** "Colour" has contrast 3.8:1
- **Problem:** "Effects" has contrast 3.8:1
- **Problem:** "Detail" has contrast 3.8:1
- **Problem:** "Exposure" has contrast 3.8:1
- **Problem:** "0.00" has contrast 2.1:1
- **Problem:** "Contrast" has contrast 3.8:1
- **Problem:** and 14 more
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-EDI-BOUNDS: Editor nothing is off screen

- **Status:** Pass, 938 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Editor; check nothing is off screen
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 540 ms
- **Measured:** elements 50; tap targets 26; off screen 0; under system bars 0

#### UX-EDI-OVERLAP: Editor controls do not overlap

- **Status:** Pass, 589 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Editor; check controls do not overlap
- **Steps:** 1. Open the Editor screen on a sample photo 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 207 ms
- **Measured:** elements 48; tap targets 24; overlapping pairs 0

#### UX-GAL-OPEN: Gallery opens quickly

- **Status:** Pass, 1145 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Gallery; check opens quickly
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 655 ms
- **Timings:** open 655 ms
- **Measured:** elements 22; tap targets 14; open ms 655

#### UX-GAL-TAP: Gallery tap targets are big enough

- **Status:** Pass, 590 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Gallery; check tap targets are big enough
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 14 tap targets, 0 under 48 dp
- **Timings:** open 176 ms
- **Measured:** elements 22; tap targets 14; small targets 0; smallest target dp 48; edit button 0

#### UX-GAL-NAME: Gallery every control has a name

- **Status:** Pass, 609 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check every control has a name
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 14 of 14 tap targets have a name
- **Timings:** open 171 ms
- **Measured:** elements 22; tap targets 14; unnamed targets 0

#### UX-GAL-TEXT: Gallery text fits

- **Status:** Pass, 590 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check text fits
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 8 texts, 0 cut off
- **Timings:** open 171 ms
- **Measured:** elements 22; tap targets 14; texts 8; cut texts 0

#### UX-GAL-SIZE: Gallery text is readable

- **Status:** Pass, 587 ms
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Gallery; check text is readable
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 8 texts measured, 0 under 11 sp
- **Timings:** open 167 ms
- **Measured:** elements 22; tap targets 14; smallest text sp 12; tiny texts 0

#### UX-GAL-CONTRAST: Gallery text has enough contrast

- **Status:** Warning, 590 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check text has enough contrast
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 8 texts sampled, 2 below the contrast they need
- **Timings:** open 170 ms
- **Measured:** elements 22; tap targets 14; lowest contrast 1.19; low contrast texts 2
- **Problem:** "5 photos, 2 videos" has contrast 1.2:1
- **Problem:** "Today" has contrast 1.2:1
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-GAL-BOUNDS: Gallery nothing is off screen

- **Status:** Pass, 595 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Gallery; check nothing is off screen
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 0 under a system bar
- **Timings:** open 170 ms
- **Measured:** elements 22; tap targets 14; off screen 0; under system bars 0

#### UX-GAL-OVERLAP: Gallery controls do not overlap

- **Status:** Warning, 604 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Gallery; check controls do not overlap
- **Steps:** 1. Open the Gallery screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 2 pairs of overlapping tap targets
- **Timings:** open 170 ms
- **Measured:** elements 22; tap targets 14; overlapping pairs 2
- **Problem:** "PresetCam" overlaps "Self-test 413 of 432 · UX-GAL-OVERLAP"
- **Problem:** "All photos" overlaps "Self-test 413 of 432 · UX-GAL-OVERLAP"

#### UX-SEL-OPEN: Self-test opens quickly

- **Status:** Pass, 792 ms
- **Kind:** Performance; severity if it fails: P2 minor
- **Config:** screen Self-test; check opens quickly
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: the screen is drawn and ready in under 800 ms
- **Expected:** The screen is drawn and ready in under 800 ms
- **Actual:** Opened in 197 ms
- **Timings:** open 197 ms
- **Measured:** elements 62; tap targets 20; open ms 197

#### UX-SEL-TAP: Self-test tap targets are big enough

- **Status:** Warning, 778 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Self-test; check tap targets are big enough
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button and control is at least 48 x 48 dp
- **Expected:** Every button and control is at least 48 x 48 dp
- **Actual:** 20 tap targets, 2 under 48 dp
- **Timings:** open 196 ms
- **Measured:** elements 62; tap targets 20; small targets 2; smallest target dp 43.05
- **Problem:** "All" is 44 x 48 dp
- **Problem:** "CAM-ZOOM-02 Photo at 1x, Fail" is 411 x 43 dp

#### UX-SEL-NAME: Self-test every control has a name

- **Status:** Pass, 770 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check every control has a name
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every button has a label or a description for TalkBack
- **Expected:** Every button has a label or a description for TalkBack
- **Actual:** 20 of 20 tap targets have a name
- **Timings:** open 194 ms
- **Measured:** elements 61; tap targets 20; unnamed targets 0

#### UX-SEL-TEXT: Self-test text fits

- **Status:** Pass, 797 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check text fits
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is cut off or overflows its box
- **Expected:** No text is cut off or overflows its box
- **Actual:** 42 texts, 0 cut off
- **Timings:** open 197 ms
- **Measured:** elements 62; tap targets 20; texts 42; cut texts 0

#### UX-SEL-SIZE: Self-test text is readable

- **Status:** Pass, 787 ms
- **Kind:** User experience; severity if it fails: P3 cosmetic
- **Config:** screen Self-test; check text is readable
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no text is smaller than 11 sp
- **Expected:** No text is smaller than 11 sp
- **Actual:** 42 texts measured, 0 under 11 sp
- **Timings:** open 204 ms
- **Measured:** elements 62; tap targets 20; smallest text sp 13; tiny texts 0

#### UX-SEL-CONTRAST: Self-test text has enough contrast

- **Status:** Warning, 786 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check text has enough contrast
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Expected:** Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)
- **Actual:** 41 texts sampled, 2 below the contrast they need
- **Timings:** open 195 ms
- **Measured:** elements 61; tap targets 20; lowest contrast 1; low contrast texts 2
- **Problem:** "Full self-test" has contrast 1.0:1
- **Problem:** "Fail" has contrast 1.0:1
- **Remark:** Text over the live camera picture changes with the scene; it was measured once

#### UX-SEL-BOUNDS: Self-test nothing is off screen

- **Status:** Pass, 771 ms
- **Kind:** User experience; severity if it fails: P2 minor
- **Config:** screen Self-test; check nothing is off screen
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: every control is fully on the screen, clear of the system bars
- **Expected:** Every control is fully on the screen, clear of the system bars
- **Actual:** 0 tap targets off the screen, 1 under a system bar
- **Timings:** open 202 ms
- **Measured:** elements 62; tap targets 20; off screen 0; under system bars 1
- **Remark:** "CAM-ZOOM-02 Photo at 1x, Fail" reaches under a system bar

#### UX-SEL-OVERLAP: Self-test controls do not overlap

- **Status:** Pass, 788 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Config:** screen Self-test; check controls do not overlap
- **Steps:** 1. Open the Self-test screen 2. Read the screen's layout as TalkBack sees it 3. Check: no two tap targets overlap
- **Expected:** No two tap targets overlap
- **Actual:** 0 pairs of overlapping tap targets
- **Timings:** open 192 ms
- **Measured:** elements 61; tap targets 20; overlapping pairs 0

### Usability

#### USE-01: Shutter is in easy thumb reach

- **Status:** Pass, 1 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: the shutter's centre is in the lower third of the screen and within the middle 60% of its width
- **Expected:** The shutter's centre is in the lower third of the screen and within the middle 60% of its width
- **Actual:** Shutter centre at 50% across and 83% down
- **Measured:** shutter x share 0.500; shutter y share 0.832

#### USE-02: Main actions are one tap from the camera

- **Status:** Warning, 0 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: gallery, mode switch, lens switch, flash, settings and preset strip are all visible on the camera screen without opening anything
- **Expected:** Gallery, mode switch, lens switch, flash, settings and preset strip are all visible on the camera screen without opening anything
- **Actual:** 5 of 6 main actions are on the camera screen
- **Measured:** entry gallery 1; entry settings 0; entry switch camera 1; entry modes 1; entry looks 1; entry presets 1
- **Problem:** Not found on the camera screen: settings

#### USE-03: Shutter to saved photo is quick

- **Status:** Fail, 0 ms
- **Kind:** Usability; severity if it fails: P1 major
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: in Photo mode at 1x a photo is saved in under 1.5 s on average; over 3 s fails
- **Expected:** In Photo mode at 1x a photo is saved in under 1.5 s on average; over 3 s fails
- **Actual:** Shutter to saved, Photo 1x: 8790 ms
- **Measured:** ms 8790; target ms 1500; limit ms 3000
- **Problem:** 8790 ms is over the 3000 ms limit

#### USE-04: Switching camera mode is quick

- **Status:** Pass, 0 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: each mode switch is ready to shoot in under 1.2 s on average; over 2.5 s fails
- **Expected:** Each mode switch is ready to shoot in under 1.2 s on average; over 2.5 s fails
- **Actual:** Average mode switch: 419 ms (target 1200 ms)
- **Measured:** ms 419; target ms 1200; limit ms 2500

#### USE-05: Zoom steps respond at once

- **Status:** Pass, 1 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: each zoom step is applied in under 400 ms; over 1 s fails
- **Expected:** Each zoom step is applied in under 400 ms; over 1 s fails
- **Actual:** Slowest zoom step: 0 ms (target 400 ms)
- **Measured:** ms 0; target ms 400; limit ms 1000

#### USE-06: Editor opens quickly

- **Status:** Pass, 1 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: a 12 MP photo opens in the editor, ready to edit, in under 1.5 s
- **Expected:** A 12 MP photo opens in the editor, ready to edit, in under 1.5 s
- **Actual:** Editor open: 718 ms (target 1500 ms)
- **Measured:** ms 718; target ms 1500; limit ms 3000

#### USE-07: Editor sliders feel live

- **Status:** Fail, 0 ms
- **Kind:** Usability; severity if it fails: P2 minor
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: a slider change renders the preview-size picture in under 120 ms on average
- **Expected:** A slider change renders the preview-size picture in under 120 ms on average
- **Actual:** Average slider render: 429 ms
- **Measured:** ms 429; target ms 120; limit ms 400
- **Problem:** 429 ms is over the 400 ms limit

#### USE-08: Every capture gives feedback

- **Status:** Pass, 1 ms
- **Kind:** Usability; severity if it fails: P1 major
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: every photo case reported a saved photo or a clear error; none was silent
- **Expected:** Every photo case reported a saved photo or a clear error; none was silent
- **Actual:** 11 of 11 captures ended with a saved file or a clear error
- **Measured:** silent 0

#### USE-09: Few steps from shot to edit

- **Status:** Warning, 0 ms
- **Kind:** Usability; severity if it fails: P3 cosmetic
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: from the camera, the last photo opens in the editor in 2 taps or fewer (thumbnail, then Edit)
- **Expected:** From the camera, the last photo opens in the editor in 2 taps or fewer (thumbnail, then Edit)
- **Actual:** 3 taps from the camera to the editor
- **Measured:** taps 3
- **Problem:** Takes 3 taps; 2 is the aim

#### USE-10: Buttons follow one style

- **Status:** Warning, 0 ms
- **Kind:** Usability; severity if it fails: P3 cosmetic
- **Steps:** 1. Use the measurements the run took on the camera, editor and screens 2. Check: every screen's tap targets are at least 48 dp, have a name, and none overlap (Style A, clean line)
- **Expected:** Every screen's tap targets are at least 48 dp, have a name, and none overlap (Style A, clean line)
- **Actual:** 9 of 15 screen checks on tap targets, names and overlaps passed
- **Measured:** checks with problems 6
- **Problem:** UX-CAM-TAP: 19 tap targets, 4 under 48 dp
- **Problem:** UX-CAM-OVERLAP: 1 pairs of overlapping tap targets
- **Problem:** UX-SET-TAP: 12 tap targets, 1 under 48 dp
- **Problem:** UX-EDI-TAP: 24 tap targets, 3 under 48 dp
- **Problem:** UX-GAL-OVERLAP: 2 pairs of overlapping tap targets
- **Problem:** UX-SEL-TAP: 20 tap targets, 2 under 48 dp

### Each preset on the camera

#### PRE-SHOT-01: Daily: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daily; id builtin.daily; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-02: Daylight RAW: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Daylight RAW; id builtin.daylight_raw; category natural; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-03: Portrait 3x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x; id builtin.portrait_3x; category portrait; mode photo; zoom 3x; format JPEG; extension BOKEH; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-04: Night: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night; id builtin.night; category night; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-05: Tripod night RAW: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Tripod night RAW; id builtin.tripod_night_raw; category night; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-06: Action: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Action; id builtin.action; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-07: Zoom 5x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Zoom 5x; id builtin.zoom_5x; category natural; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-08: Video 4K30: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Video 4K30; id builtin.video_4k30; category natural; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-09: Golden hour: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Golden hour; id builtin.golden_hour; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Golden hour; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-10: Landscape: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Landscape; id builtin.landscape; category landscape; mode photo; zoom 1x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-11: Architecture 0.6x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Architecture 0.6x; id builtin.architecture; category landscape; mode photo; zoom 0.6x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-12: Portrait 3x warm: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Portrait 3x warm; id builtin.portrait_natural; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-13: Food: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Food; id builtin.food; category food; mode photo; zoom 2x; format JPEG; extension NONE; look Fresh food; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-14: Close-up / macro: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Close-up / macro; id builtin.macro; category food; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-15: Concert: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Concert; id builtin.concert; category sport; mode photo; zoom 2x; format RAW_JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-16: Kids & pets: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Kids & pets; id builtin.kids_pets; category sport; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-17: Night city: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night city; id builtin.night_city; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-18: Selfie natural: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie natural; id builtin.selfie_natural; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-19: Selfie bright: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie bright; id builtin.selfie_bright; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-20: Selfie warm glow: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie warm glow; id builtin.selfie_warm; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Golden hour; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-21: Selfie portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie portrait; id builtin.selfie_portrait; category selfie; mode photo; zoom 1x; format JPEG; extension BOKEH; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-22: Selfie beauty: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie beauty; id builtin.selfie_beauty; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-23: Selfie night: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie night; id builtin.selfie_night; category selfie; mode photo; zoom 1x; format JPEG; extension NIGHT; look Natural; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-24: Reels 1080p: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Reels 1080p; id builtin.reels; category social; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-25: Vlog selfie: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog selfie; id builtin.vlog_selfie; category social; mode video; zoom 1x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens front; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Record 2 seconds and stop 5. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-26: Cinematic 24: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic 24; id builtin.cinematic_24; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-27: Cinematic flat: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic flat; id builtin.cinematic_flat; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Flat; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-28: Cinematic night: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic night; id builtin.cinematic_night; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Night tungsten; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-29: Smooth 60: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smooth 60; id builtin.smooth_60; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-30: Slow-mo 240: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 240; id builtin.slow_mo_240; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=240, audio=false)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-31: Slow-mo 120: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Slow-mo 120; id builtin.slow_mo_120; category sport; mode video; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=120, audio=false)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-32: Beauty portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Beauty portrait; id builtin.beauty_portrait; category portrait; mode photo; zoom 1x; format JPEG; extension NONE; look Soft glow; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-33: Vivid everyday: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid everyday; id builtin.vivid_everyday; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Vivid pop; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-34: True tone: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset True tone; id builtin.true_tone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look True tone; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-35: Mono street: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Mono street; id builtin.mono_street; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-36: Film 400: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Film 400; id builtin.film_400; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Warm film; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-37: Vivid: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vivid; id builtin.vivid; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-38: Muted fade: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Muted fade; id builtin.muted; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Matte fade; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-39: Selfie B&W: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Selfie B&W; id builtin.selfie_mono; category selfie; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens front; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. The camera turns to the front lens 3. Wait for the camera to be ready 4. Press the shutter and wait for the save 5. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-40: Cinematic B&W: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic B&W; id builtin.cinematic_mono; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-41: Cinematic film: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Cinematic film; id builtin.cinematic_film; category cinematic; mode video; zoom 1x; format JPEG; extension NONE; look Teal & orange; merge OFF; lens back; smart auto false; video VideoSettings(quality=UHD, fps=24, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-42: HDR 60: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR 60; id builtin.hdr_60; category hdr; mode video; zoom 1x; format JPEG; extension NONE; look Original; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=60, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-43: Vlog walk: records on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Vlog walk; id builtin.vlog_walk; category social; mode video; zoom 0.6x; format JPEG; extension NONE; look Bright & airy; merge OFF; lens back; smart auto false; video VideoSettings(quality=FHD, fps=30, audio=true)
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Record 2 seconds and stop 4. Check the result and the time it took
- **Expected:** The preset records and saves a clip
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-44: Moon: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Moon; id builtin.moon; category night; mode photo; zoom 10x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-45: Sport 5x: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Sport 5x; id builtin.sport_5x; category sport; mode photo; zoom 5x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-46: Street zone focus: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Street zone focus; id builtin.street_zone; category film; mode photo; zoom 1x; format JPEG; extension NONE; look Rich contrast; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-47: Backlit portrait: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Backlit portrait; id builtin.backlit_portrait; category portrait; mode photo; zoom 3x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-48: Snow & beach: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Snow & beach; id builtin.snow_beach; category landscape; mode photo; zoom 1x; format JPEG; extension NONE; look Natural; merge OFF; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-49: Smart photo: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Smart photo; id builtin.smart_photo; category natural; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge SMART; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-50: Night stack: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset Night stack; id builtin.night_stack; category night; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge NIGHT; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

#### PRE-SHOT-51: HDR merge: takes a photo on the camera

- **Status:** Skipped, 0 ms
- **Kind:** Functional; severity if it fails: P1 major
- **Config:** preset HDR merge; id builtin.hdr_merge; category hdr; mode photo; zoom 1x; format JPEG; extension NONE; look Original; merge HDR; lens back; smart auto false
- **Steps:** 1. Pick the preset on the camera 2. Wait for the camera to be ready 3. Press the shutter and wait for the save 4. Check the result and the time it took
- **Expected:** The preset saves a photo in its format and look
- **Actual:** Not part of this run
- **Remark:** Left out when the run was started

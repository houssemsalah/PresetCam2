# Full self-test on the emulator (Android 17, API 37)

- Paused after 121 of 432 cases; 121 results saved.
- Finished: 302 passed, 34 warnings, 29 failed, 0 errors, 67 skipped, 0 left; 7m 12s of test time.
- Camera modes and zoom: 4 pass, 0 warn, 7 fail, 0 error, 12 skip
- Presets: 93 pass, 9 warn, 0 fail, 0 error, 0 skip
- Looks: 12 pass, 7 warn, 0 fail, 0 error, 0 skip
- Editor sliders: 95 pass, 1 warn, 1 fail, 0 error, 0 skip
- Editor tools: 36 pass, 2 warn, 3 fail, 0 error, 0 skip
- Portrait tools: 19 pass, 0 warn, 13 fail, 0 error, 0 skip
- AI tools: 2 pass, 0 warn, 1 fail, 0 error, 4 skip
- Saving and export: 3 pass, 2 warn, 0 fail, 0 error, 0 skip
- Engine and speed: 3 pass, 1 warn, 1 fail, 0 error, 0 skip
- User experience: 30 pass, 9 warn, 1 fail, 0 error, 0 skip
- Usability: 5 pass, 3 warn, 2 fail, 0 error, 0 skip
- Each preset on the camera: 0 pass, 0 warn, 0 fail, 0 error, 51 skip

## Failed and errors

- **CAM-MODE-01** Auto mode takes a photo: Fail. Auto at 1x: no photo, The camera did not switch to Auto (No photo: The camera did not switch to Auto)
- **CAM-MODE-02** Photo mode takes a photo: Fail. Photo at 1x: 1.2 MP photo, saved in 9566 ms, brightness 101, 0.0% clipped (Took 9566 ms to save (aim under 1500 ms))
- **CAM-MODE-03** Pro mode takes a photo: Fail. Pro at 1x: 1.2 MP photo, saved in 5771 ms, brightness 101, 0.0% clipped (Took 5771 ms to save (aim under 1500 ms))
- **CAM-MODE-06** Beauty mode takes a photo: Fail. Beauty at 1x: 1.2 MP photo, saved in 29927 ms, brightness 100, 0.0% clipped (Took 29927 ms to save (aim under 3000 ms))
- **CAM-MODE-07** RAW HDR mode takes a photo: Fail. RAW HDR at 1x: no photo, The RAW burst could not be captured (No photo: The RAW burst could not be captured)
- **CAM-ZOOM-02** Photo at 1x: Fail. Photo at 1x: 1.2 MP photo, saved in 8014 ms, brightness 101, 0.0% clipped (Took 8014 ms to save (aim under 1500 ms))
- **CAM-FRONT-01** Front camera takes a selfie: Fail. Front camera: no photo, The camera is restarting. Take the photo again in a moment (No photo: The camera is restarting. Take the photo again in a moment)
- **DEV-033** Colour > Yellow luminance: Fail. Yellow luminance went the wrong way: 140.96 at the low end, 0.00 at the high end (Expected brighter in its colour band as the value goes up, measured the opposite; The phone's result differs from the reference engine (18.0 dB))
- **TOOL-32** Tool Noise (painted): Fail. Noise painted at 60: change 0.8 inside, 0.00 outside (The painted area hardly changed (RMSE 0.80))
- **TOOL-34** Tool Colour noise (painted): Fail. Colour noise painted at 60: change 1.0 inside, 0.00 outside (The painted area hardly changed (RMSE 1.02))
- **TOOL-38** Tool Defringe (painted): Fail. Defringe painted at 60: change 1.0 inside, 0.00 outside (The painted area hardly changed (RMSE 0.99))
- **POR-03** Acne (Auto): Fail. Acne at 70 on 1 face(s): change 0.0, background 0.00 (The face hardly changed (RMSE 0.00))
- **POR-04** Acne (Manual): Fail. Acne painted at 70: change 0.0 inside, 0.00 outside (The painted area hardly changed (RMSE 0.00))
- **POR-05** Skin tone (Auto): Fail. Skin tone at 50 on 1 face(s): change 0.3, background 0.00 (The face hardly changed (RMSE 0.27))
- **POR-09** Dark circles (Auto): Fail. Dark circles at 55 on 1 face(s): change 0.3, background 0.00 (The face hardly changed (RMSE 0.30))
- **POR-11** Whiten (Auto): Fail. Whiten at 45 on 1 face(s): change 0.1, background 0.00 (The face hardly changed (RMSE 0.14))
- **POR-13** Eyes (Auto): Fail. Eyes at 40 on 1 face(s): change 0.1, background 0.00 (The face hardly changed (RMSE 0.06))
- **POR-15** Eye size (Auto): Fail. Eye size at 30 on 1 face(s): change 0.2, background 0.00 (The face hardly changed (RMSE 0.21))
- **POR-20** Contour (Auto): Fail. Contour at 35 on 1 face(s): change 0.2, background 0.00 (The face hardly changed (RMSE 0.22))
- **POR-22** Makeup (Auto): Fail. Makeup at 45 on 1 face(s): change 0.2, background 0.00 (The face hardly changed (RMSE 0.17))
- **POR-23** Teeth fix (Auto): Fail. Teeth fix at 50 on 1 face(s): change 0.2, background 0.00 (The face hardly changed (RMSE 0.15))
- **POR-24** Hair (Auto): Fail. Hair at 50 on 1 face(s): change 0.1, background 0.00 (The face hardly changed (RMSE 0.07))
- **POR-27** Nose (Auto): Fail. Nose at 35 on 1 face(s): change 0.2, background 0.00 (The face hardly changed (RMSE 0.16))
- **POR-31** Body (Auto): Fail. Body was left out by the editor: Paint over the part to slim (Paint over the part to slim)
- **AI-07** Lens blur (built in): Fail. Lens blur was left out by the editor: Couldn't find the subject (Couldn't find the subject)
- **ENG-05** Slider preview speed: Fail. Slider preview render: 429 ms (429 ms is over the 400 ms limit)
- **UX-CAM-TAP** Camera tap targets are big enough: Fail. 19 tap targets, 4 under 48 dp ("Show looks" is 36 x 36 dp; "Preset Night" is 30 x 36 dp; "Preset Kids & pets" is 30 x 36 dp; "More modes" is 40 x 40 dp)
- **USE-03** Shutter to saved photo is quick: Fail. Shutter to saved, Photo 1x: 8790 ms (8790 ms is over the 3000 ms limit)
- **USE-07** Editor sliders feel live: Fail. Average slider render: 429 ms (429 ms is over the 400 ms limit)
- Export: PresetCam-selftest_20261224_203704_432of432.zip, 32447 KB
- Self-test screen shown

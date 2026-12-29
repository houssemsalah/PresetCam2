# Full self-test on the emulator (Android 17, API 37)

- First camera case CAM-MODE-01: Fail. Auto at 1x: 1.2 MP photo, saved in 83950 ms, brightness 90, 0.0% clipped
- Paused after 121 of 473 cases; 121 results saved.
- Finished: 368 passed, 16 warnings, 18 failed, 2 errors, 69 skipped, 0 left; 15m 59s of test time.
- Camera modes and zoom: 11 pass, 0 warn, 9 fail, 0 error, 12 skip
- Presets: 105 pass, 0 warn, 0 fail, 0 error, 0 skip
- Looks: 18 pass, 1 warn, 0 fail, 0 error, 0 skip
- Editor sliders: 96 pass, 1 warn, 0 fail, 0 error, 0 skip
- Editor tools: 41 pass, 0 warn, 0 fail, 0 error, 0 skip
- Portrait tools: 21 pass, 4 warn, 6 fail, 0 error, 0 skip
- AI tools: 3 pass, 0 warn, 0 fail, 0 error, 4 skip
- Saving and export: 3 pass, 2 warn, 0 fail, 0 error, 0 skip
- Engine and speed: 16 pass, 1 warn, 1 fail, 2 error, 0 skip
- User experience: 35 pass, 5 warn, 0 fail, 0 error, 0 skip
- Usability: 6 pass, 2 warn, 1 fail, 0 error, 1 skip
- Restarts, interrupts and storage: 13 pass, 0 warn, 1 fail, 0 error, 0 skip
- Each preset on the camera: 0 pass, 0 warn, 0 fail, 0 error, 52 skip
- Scenes you aim at (optional): 0 pass, 0 warn, 0 fail, 0 error, 0 skip
- Stress run (optional): 0 pass, 0 warn, 0 fail, 0 error, 0 skip

## Failed and errors

- **CAM-MODE-01** Auto mode takes a photo: Fail. Auto at 1x: 1.2 MP photo, saved in 83950 ms, brightness 90, 0.0% clipped (Took 83950 ms to save, over twice the 2500 ms limit)
- **CAM-MODE-02** Photo mode takes a photo: Fail. Photo at 1x: 1.2 MP photo, saved in 24842 ms, brightness 101, 0.0% clipped (Took 24842 ms to save, over twice the 2500 ms limit)
- **CAM-MODE-03** Pro mode takes a photo: Fail. Pro at 1x: 1.2 MP photo, saved in 24360 ms, brightness 100, 0.0% clipped (Took 24360 ms to save, over twice the 2500 ms limit)
- **CAM-MODE-06** Beauty mode takes a photo: Fail. Beauty at 1x: 1.2 MP photo, saved in 81811 ms, brightness 101, 0.0% clipped (Took 81811 ms to save, over twice the 3000 ms limit)
- **CAM-MODE-07** RAW HDR mode takes a photo: Fail. RAW HDR at 1x: no photo, The RAW burst could not be captured (No photo: The RAW burst could not be captured; The app logged 1 error during this case and carried on: [CameraEngine] RAW burst frame failed (code 1) | androidx.camera.core.ImageCaptureException: Image with an unsupported format was used)
- **CAM-ZOOM-02** Photo at 1x: Fail. Photo at 1x: 1.2 MP photo, saved in 2822 ms, brightness 100, 0.0% clipped (Took 2822 ms to save, over twice the 1000 ms limit)
- **CAM-FRONT-01** Front camera takes a selfie: Fail. Front camera: no photo, The camera is restarting. Take the photo again in a moment (No photo: The camera is restarting. Take the photo again in a moment)
- **CAM-VID-01** Video records a clip: Fail. Video: clip saved, started in 524 ms, saved 165 ms after stop (The app logged 1 error during this case and carried on: [CameraEngine] Recording finalized with error 8 (no valid data) after 0.0 s, stopped by shutter button | java.lang.RuntimeException: Recording was stopped before any data could be produced.)
- **PRO-LIVE-08** Pro: Manual focus to 50 cm shows at once: Fail. Pro: Manual focus to 50 cm shows at once: focus 0.1 D never showed in the viewfinder (Not shown after 5 s (turned 1 ms after the first stop))
- **POR-03** Acne (Auto): Fail. Acne at 70 on a 369 px face: 0%-88% of each of 6 spots removed (mean 43%), skin around them changed at most 0.9 levels (3 of 6 spots were left in place (spot 2: 0%, spot 5: 0%, spot 6: 0% removed))
- **POR-05** Skin tone (Auto): Fail. Skin tone: brown blotches 1%-29% gone (at 50, 369 px face) (Only 13% of the brown blotches overall went; Only 29% of the brown blotch on the left cheek went; Only 11% of the brown blotch on the right cheek went; Only 1% of the brown blotch on the forehead went)
- **POR-06** Skin tone (Manual): Fail. Skin tone: brown blotches -36%-68% gone (painted, 369 px face) (Only 32% of the brown blotches overall went; Only -36% of the brown blotch on the left cheek went; Only 9% of the brown blotch on the forehead went)
- **POR-15** Eye size (Auto): Fail. Eye size at 30 on 1 face(s): change 3.6 where it worked (0.3% of the photo), background 0.00, beside the face 0.0% moved (Only 0.347% of the photo changed by more than 3 levels: under what anyone sees)
- **POR-23** Teeth fix (Auto): Fail. Teeth fix at 50 on 1 face(s): change 4.8 where it worked (0.1% of the photo), background 0.00, beside the face 0.0% moved (Only 0.143% of the photo changed by more than 3 levels: under what anyone sees)
- **POR-27** Nose (Auto): Fail. Nose at 35 on 1 face(s): change 2.4 where it worked (0.4% of the photo), background 0.00, beside the face 0.0% moved (Only 0.449% of the photo changed by more than 3 levels: under what anyone sees)
- **ENG-04** Memory stays steady: Error. Did not finish within 60 s (Timed out)
- **ENG-05** Slider preview speed: Error. Did not finish within 60 s (Timed out)
- **ENG-06** Dehaze speed at full size: Fail. Dehaze +100 at 12 MP with JPEG block smoothing: 14898 ms (14898 ms is over the 6000 ms limit)
- **USE-03** Shutter to saved photo is quick: Fail. Shutter to saved, Photo 1x: 13832 ms (13832 ms is over the 3000 ms limit)
- **ROB-INT-03** Camera taken away while a video records: Fail. Camera taken away while a video records: back in 317 ms, next photo saved (What was in progress was lost and the app said nothing)
- Export: Lumora-selftest_20261229_035507_473of473.zip, 40982 KB
- Results export: 2 zip parts, 42559 KB of pictures, 8 full-size photos: Lumora-selftest_20261229_035507_473of473_part1of2.zip, Lumora-selftest_20261229_035507_473of473_part2of2.zip
- Self-test screen shown

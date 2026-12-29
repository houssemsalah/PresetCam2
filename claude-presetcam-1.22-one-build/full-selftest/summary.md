# Full self-test on the emulator (Android 17, API 37)

- First camera case CAM-MODE-01: Fail. Auto at 1x: 1.2 MP photo, saved in 42893 ms, brightness 91, 0.0% clipped
- Paused after 121 of 473 cases; 121 results saved.
- Finished: 371 passed, 18 warnings, 15 failed, 0 errors, 69 skipped, 0 left; 8m 55s of test time.
- Camera modes and zoom: 11 pass, 0 warn, 9 fail, 0 error, 12 skip
- Presets: 105 pass, 0 warn, 0 fail, 0 error, 0 skip
- Looks: 18 pass, 1 warn, 0 fail, 0 error, 0 skip
- Editor sliders: 96 pass, 1 warn, 0 fail, 0 error, 0 skip
- Editor tools: 41 pass, 0 warn, 0 fail, 0 error, 0 skip
- Portrait tools: 21 pass, 6 warn, 4 fail, 0 error, 0 skip
- AI tools: 3 pass, 0 warn, 0 fail, 0 error, 4 skip
- Saving and export: 3 pass, 2 warn, 0 fail, 0 error, 0 skip
- Engine and speed: 18 pass, 1 warn, 1 fail, 0 error, 0 skip
- User experience: 35 pass, 4 warn, 0 fail, 0 error, 1 skip
- Usability: 6 pass, 3 warn, 1 fail, 0 error, 0 skip
- Restarts, interrupts and storage: 14 pass, 0 warn, 0 fail, 0 error, 0 skip
- Each preset on the camera: 0 pass, 0 warn, 0 fail, 0 error, 52 skip
- Scenes you aim at (optional): 0 pass, 0 warn, 0 fail, 0 error, 0 skip
- Stress run (optional): 0 pass, 0 warn, 0 fail, 0 error, 0 skip

## Failed and errors

- **CAM-MODE-01** Auto mode takes a photo: Fail. Auto at 1x: 1.2 MP photo, saved in 42893 ms, brightness 91, 0.0% clipped (Took 42893 ms to save, over twice the 2500 ms limit)
- **CAM-MODE-02** Photo mode takes a photo: Fail. Photo at 1x: 1.2 MP photo, saved in 20474 ms, brightness 100, 0.0% clipped (Took 20474 ms to save, over twice the 2500 ms limit)
- **CAM-MODE-03** Pro mode takes a photo: Fail. Pro at 1x: 1.2 MP photo, saved in 15678 ms, brightness 100, 0.0% clipped (Took 15678 ms to save, over twice the 2500 ms limit)
- **CAM-MODE-06** Beauty mode takes a photo: Fail. Beauty at 1x: 1.2 MP photo, saved in 39865 ms, brightness 101, 0.0% clipped (Took 39865 ms to save, over twice the 3000 ms limit)
- **CAM-MODE-07** RAW HDR mode takes a photo: Fail. RAW HDR at 1x: no photo, The RAW burst could not be captured (No photo: The RAW burst could not be captured; The app logged 1 error during this case and carried on: [CameraEngine] RAW burst frame failed (code 1) | androidx.camera.core.ImageCaptureException: Image with an unsupported format was used)
- **CAM-ZOOM-02** Photo at 1x: Fail. Photo at 1x: 1.2 MP photo, saved in 2548 ms, brightness 101, 0.0% clipped (Took 2548 ms to save, over twice the 1000 ms limit)
- **CAM-FRONT-01** Front camera takes a selfie: Fail. Front camera: 2.8 MP photo, saved in 9255 ms, brightness 164, 2.3% clipped (Took 9255 ms to save, over twice the 1000 ms limit)
- **CAM-VID-01** Video records a clip: Fail. Video: clip saved, started in 1714 ms, saved 36 ms after stop (Recording took 1714 ms to start (aim under 1000 ms); The app logged 1 error during this case and carried on: [CameraEngine] Recording finalized with error 4 (camera stopped delivering frames) after 0.0 s, ended by the recorder (camera stopped delivering frames) | java.lang.RuntimeException: The video frame producer became inactive before any data was received.)
- **PRO-LIVE-08** Pro: Manual focus to 50 cm shows at once: Fail. Pro: Manual focus to 50 cm shows at once: focus 0.1 D never showed in the viewfinder (Not shown after 5 s (turned 1 ms after the first stop))
- **POR-03** Acne (Auto): Fail. Acne at 70 on a 369 px face: 0%-88% of each of 6 spots removed (mean 43%), skin around them changed at most 0.9 levels (3 of 6 spots were left in place (spot 2: 0%, spot 5: 0%, spot 6: 0% removed))
- **POR-15** Eye size (Auto): Fail. Eye size at 30 on 1 face(s): change 3.6 where it worked (0.3% of the photo), background 0.00, beside the face 0.0% moved (Only 0.347% of the photo changed by more than 3 levels: under what anyone sees)
- **POR-23** Teeth fix (Auto): Fail. Teeth fix at 50 on 1 face(s): change 4.8 where it worked (0.1% of the photo), background 0.00, beside the face 0.0% moved (Only 0.143% of the photo changed by more than 3 levels: under what anyone sees)
- **POR-27** Nose (Auto): Fail. Nose at 35 on 1 face(s): change 2.4 where it worked (0.4% of the photo), background 0.00, beside the face 0.0% moved (Only 0.449% of the photo changed by more than 3 levels: under what anyone sees)
- **ENG-06** Dehaze speed at full size: Fail. Dehaze +100 at 12 MP with JPEG block smoothing: 9570 ms (9570 ms is over the 6000 ms limit)
- **USE-03** Shutter to saved photo is quick: Fail. Shutter to saved, Photo 1x: 11511 ms (11511 ms is over the 3000 ms limit)
- Export: Lumora-selftest_20261229_074408_473of473.zip, 40996 KB
- Results export: 2 zip parts, 42652 KB of pictures, 9 full-size photos: Lumora-selftest_20261229_074408_473of473_part1of2.zip, Lumora-selftest_20261229_074408_473of473_part2of2.zip
- Self-test screen shown

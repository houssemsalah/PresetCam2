# Full self-test on the emulator (Android 17, API 37)

- First camera case CAM-MODE-01: Fail. Auto at 1x: 1.2 MP photo, saved in 85544 ms, brightness 90, 0.0% clipped
- Paused after 121 of 472 cases; 121 results saved.
- Finished: 376 passed, 15 warnings, 13 failed, 0 errors, 68 skipped, 0 left; 11m 28s of test time.
- Camera modes and zoom: 12 pass, 1 warn, 7 fail, 0 error, 12 skip
- Presets: 105 pass, 0 warn, 0 fail, 0 error, 0 skip
- Looks: 18 pass, 1 warn, 0 fail, 0 error, 0 skip
- Editor sliders: 96 pass, 1 warn, 0 fail, 0 error, 0 skip
- Editor tools: 41 pass, 0 warn, 0 fail, 0 error, 0 skip
- Portrait tools: 29 pass, 0 warn, 2 fail, 0 error, 0 skip
- AI tools: 3 pass, 0 warn, 0 fail, 0 error, 4 skip
- Saving and export: 3 pass, 2 warn, 0 fail, 0 error, 0 skip
- Engine and speed: 17 pass, 1 warn, 1 fail, 0 error, 0 skip
- User experience: 34 pass, 6 warn, 0 fail, 0 error, 0 skip
- Usability: 5 pass, 3 warn, 2 fail, 0 error, 0 skip
- Restarts, interrupts and storage: 13 pass, 0 warn, 1 fail, 0 error, 0 skip
- Each preset on the camera: 0 pass, 0 warn, 0 fail, 0 error, 52 skip
- Scenes you aim at (optional): 0 pass, 0 warn, 0 fail, 0 error, 0 skip
- Stress run (optional): 0 pass, 0 warn, 0 fail, 0 error, 0 skip

## Failed and errors

- **CAM-MODE-01** Auto mode takes a photo: Fail. Auto at 1x: 1.2 MP photo, saved in 85544 ms, brightness 90, 0.0% clipped (Took 85544 ms to save (aim under 2500 ms))
- **CAM-MODE-02** Photo mode takes a photo: Fail. Photo at 1x: 1.2 MP photo, saved in 20817 ms, brightness 101, 0.0% clipped (Took 20817 ms to save (aim under 1500 ms))
- **CAM-MODE-03** Pro mode takes a photo: Fail. Pro at 1x: 1.2 MP photo, saved in 19527 ms, brightness 101, 0.0% clipped (Took 19527 ms to save (aim under 1500 ms))
- **CAM-MODE-06** Beauty mode takes a photo: Fail. Beauty at 1x: 1.2 MP photo, saved in 77753 ms, brightness 101, 0.0% clipped (Took 77753 ms to save (aim under 3000 ms))
- **CAM-MODE-07** RAW HDR mode takes a photo: Fail. RAW HDR at 1x: no photo, The RAW burst could not be captured (No photo: The RAW burst could not be captured)
- **CAM-FRONT-01** Front camera takes a selfie: Fail. Front camera: 2.8 MP photo, saved in 15977 ms, brightness 165, 2.7% clipped (Took 15977 ms to save (aim under 1500 ms))
- **PRO-LIVE-08** Pro: Manual focus to 50 cm shows at once: Fail. Pro: Manual focus to 50 cm shows at once: focus 0.1 D never showed in the viewfinder (Not shown after 5 s (turned 1 ms after the first stop))
- **POR-03** Acne (Auto): Fail. Acne at 70 on 1 face(s): change 0.0 where it worked (0.0% of the photo), background 0.00 (The face hardly changed (RMSE 0.00 where it worked))
- **POR-04** Acne (Manual): Fail. Acne painted at 70: change 0.0 inside, 0.00 outside (The painted area hardly changed (RMSE 0.00))
- **ENG-05** Slider preview speed: Fail. Slider preview render: 524 ms (524 ms is over the 400 ms limit)
- **USE-03** Shutter to saved photo is quick: Fail. Shutter to saved, Photo 1x: 11764 ms (11764 ms is over the 3000 ms limit)
- **USE-07** Editor sliders feel live: Fail. Average slider render: 524 ms (524 ms is over the 400 ms limit)
- **ROB-INT-03** Camera taken away while a video records: Fail. Camera taken away while a video records: back in 260 ms, next photo saved (What was in progress was lost and the app said nothing)
- Export: Lumora-selftest_20261225_142554_472of472.zip, 36559 KB
- Results export: 2 zip parts, 38109 KB of pictures, 9 full-size photos: Lumora-selftest_20261225_142554_472of472_part1of2.zip, Lumora-selftest_20261225_142554_472of472_part2of2.zip
- Self-test screen shown

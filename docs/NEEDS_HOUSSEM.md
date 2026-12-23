# Checks only Houssem can do (Galaxy S25 Ultra)

Install the debug APK from the GitHub pre-release `apk-claude-presetcam-deep-review` (newest asset). Until each check is done,
the matching ledger item stays **unverified**. Results: paste the numbers or attach the Camera Lab export in the PresetCam task.

1. **Shutter lag and dropped taps (R-014, R-015).** Photo mode, 1x, good light. Tap the shutter 10 times as fast as you can.
   Open Settings > Camera Lab > Timings and send the shutter lag and shot-to-shot lines, and how many photos the gallery shows.
2. **3x RAW (R-016).** Pro mode, RAW+JPEG, tap 3x, take one photo; then pinch to 2.5x and take one. Send both DNG and JPEG names,
   and say whether the DNG framing matches the JPEG.
3. **Night merge then Back (R-018).** Dark room, Night mode, take a photo and press Back at once. Reopen the gallery after 1 minute:
   is the Night photo there?
4. **Night memory (R-002).** Night mode, take 5 photos back to back without waiting. Any crash? Then Camera Lab > Export and send the file.
5. **10-minute 4K30 video (R-020, R-024).** Video mode, 4K 30, record 10 minutes indoors. Send the file's resolution and frame rate
   (Gallery > details) and whether a heat note appeared.
6. **Heat note (R-003).** Use the camera normally for 15 minutes. Did "Phone is warm" appear? It should not appear unless the phone is hot.
7. **Arabic (R-037, R-038).** Phone language Arabic. Open the camera: screenshot the viewfinder and the editor.
8. **Largest font (R-046).** Settings > Display > Font size max. Screenshot the camera and editor.
9. **Haptics (R-047).** Zoom from 0.6x to 10x slowly and switch modes: do you feel a tick at each lens and mode?
10. **Display P3 photo edit (R-025).** Take a photo with the Samsung camera (P3), open it in PresetCam editor, apply any look, save.
    Send both files.
11. **Lightroom reference (R-029).** Export one of your Mastin Labs or Presetpro presets applied in Lightroom Mobile to a photo, and the
    preset file; I compare PresetCam's import against it.
12. **Reference photos.** The same scene shot with the Samsung camera (1x and 3x, and Night) and with PresetCam, side by side, for
    colour and detail scoring.
13. **Shutter lag, Quality against Speed (R-015).** Photo mode, Daily preset, 1x, good light, flash off, Ultra HDR off
    (Settings > Auto HDR). Settings > Capture priority > Best quality: tap 10 times, a second apart. Then Fastest shot: the same 10 taps.
    Camera Lab > Export and send the file (it has a "frames in N ms" line per photo), plus one photo of each, same scene,
    so detail and noise can be compared at 100%.
14. **Saved photo after a closed app (R-007).** Take a photo with a look on, then swipe PresetCam away from Recents at once.
    Reopen PresetCam, then open the photo in Gallery: does it open and show the look? Repeat 3 times.

## 15. Stock camera launch layout (R-039)
1. Close the Samsung Camera app fully, then open it in Photo mode.
2. Before touching anything, take a screenshot.
3. Send it, so I can match whether the zoom numbers or the quick-settings panel show first.

## 16. HDR bracket colour under mixed light (R-008)
1. Pick a preset with HDR bracket, in a room lit by a window and a warm lamp.
2. Turn on the details overlay (it shows AWB state) and take 3 photos.
3. While "Hold still" shows, the overlay should read AWB LOCKED.
4. Send one photo and the Camera Lab log; I'll check the frames merged without colour bands.

## 17. Viewfinder smoothness with Smart Auto, histogram and tracking on (R-043)
1. Turn on Smart Auto, the live histogram and scene suggestions; tap a subject to track it.
2. Pan slowly for 20 seconds.
3. Export the Camera Lab log and say whether the preview stuttered.

## 18. Microphone permission (R-045)
1. In Android Settings > Apps > PresetCam > Permissions, set Microphone to "Don't allow".
2. Open PresetCam, switch to Video: it should show "Mic off · tap to allow" and not ask on its own.
3. Tap the note and allow. Record 5 seconds and check the video has sound, without restarting the app.

## 19. Video size and frame rate (R-020, R-021)
1. Video mode, 4K, 30 fps, photos while recording on. Record 5 seconds.
2. Pro video, FHD, 24 fps, then 60 fps, with a manual shutter of 1/250 s. Record 5 seconds of each.
3. In Gallery > details, note each video's size and frame rate (expected: 3840x2160, 24 fps, 60 fps), or send the files.

## 20. Slow motion real frame rate (R-022)
1. Slow motion, 240, FHD, good light. Record 5 seconds of something moving.
2. If a note says "Slow motion: ... about N of 240 frames per second", send that note.
3. Export the Camera Lab log and send it with the clip.

## 21. Leaving the app during a Night merge (R-051)
1. Night mode, dark room. Take a photo and press Home straight away.
2. Open two or three heavy apps (a game, the browser), wait 30 seconds.
3. Open Gallery: is the Night photo there? Repeat 3 times.


## 22. HDR beside a bright window (R-009)
1. Indoors in daylight, stand so a bright window fills about a third of the frame and a plain wall is next to it.
2. Take the same shot in PresetCam (HDR on) and in Samsung Camera, holding the phone still.
3. Send both photos. Look for a dark or bright band on the wall along the window frame, and for doubled edges.

## 23. An imported .cube style on a real photo (R-053)
1. Install the latest debug APK from the GitHub pre-releases.
2. In Import, pick any .cube LUT file you use in Lightroom or another app.
3. Open a photo in the editor, go to Looks, and tap the style under Your styles.
4. Slide Intensity to 50% and 100%, save, and open the same photo with the same LUT in the other app.
5. Tell me whether the two match, and send both if they don't.

## 24. Lightroom Calibration on an imported preset (R-054)
1. Pick one of your Lightroom presets that moves Calibration (Mastin Labs and most film presets do; in Lightroom's Calibration panel, Red/Green/Blue Primary aren't 0).
2. In Lightroom Mobile, apply it to one photo from your S25 Ultra and export a JPEG.
3. Install the latest debug APK, import the same preset, and apply it to the same photo in PresetCam's editor. Colour > Profile shows the Calibration sliders it set.
4. Save, and send me both JPEGs. I'll tune how strong the primaries' hue and saturation are to match.

## 25. A photo's edits come back when opened another way (R-032)

1. Install the newest test APK from this branch.
2. Open a photo from PresetCam's own gallery, move Exposure to +1, and go back.
3. Open the same photo from Samsung Gallery with Share > PresetCam, or from the Files app with Open with > PresetCam.
4. Tell me whether Exposure shows +1. If it shows 0, tell me which app you opened it from.

## 26. An HDR photo's bright parts on the phone's HDR screen (R-010)
1. Install the newest test APK from this branch.
2. Outside on a sunny day, put someone in a white shirt in front of a bright sky.
3. Take one photo in PresetCam with HDR on, and the same shot in Samsung Camera.
4. Open both in Samsung Gallery at full brightness. Tell me whether the white shirt glows in either one, and whether the sky looks as bright as in Samsung's photo.
5. Send both photos.

## 27. A recording that stops by itself says why (R-060)
1. Install the latest build. Fill the phone until less than 1 GB is free (copy a few large videos).
2. Start a 4K video and leave it running until it stops by itself.
3. Expected: a message at the top says "Recording stopped and saved: the storage is full." and the clip is in the gallery.
4. Tell me what it said, or that nothing showed. Free the space again afterwards.

## 28. Where a save's time goes on your phone (R-066)
1. Install the newest test APK from this branch.
2. Open a 12 MP photo in the editor, make the same kind of edit as the one that felt slow (a preset or sliders), and press Save. Note roughly how many seconds it took.
3. Then do one more save with one AI tool on (AI denoise), and wait for it to finish.
4. Settings > Diagnostics > Share error report with AI, and send it to me. Each save writes a line starting "Saved 4000x3000 in ... ms" with the time of each stage and whether the photo was developed on the GPU or the CPU; each AI tool writes how many tiles it ran, on which chip (NPU, GPU or CPU), and how long it took.
5. Also try pressing Back while a save runs: you should see "Still saving your copy", then a message when it lands in Pictures/PresetCam.

## 29. TalkBack on the looks row (R-078)
1. Turn on TalkBack (Settings > Accessibility > TalkBack).
2. Open PresetCam, tap the looks button on the quick bar, then swipe right to move through the looks.
3. Expected: each swipe reads the next look ("Vivid", "Warm"...) and focus stays put between swipes.
4. Tell me if focus jumps back, skips, or reads the same look twice. Turn TalkBack off afterwards.

# Moon takes a normal photo when no moon is in view (IQ5 / C6)

**Report.** 1.23.24 run, PRE-SHOT-44: Moon in a room saved a black 25 MP photo (mean luma 1.6 of 255,
54% of pixels crushed, spread 0.87). The image reviewer scored it 0/10 ("10x Moon / Pro saved black"); the
first review asked for "no moon found" instead of a black save. The self-test called it "Dark as expected".

**Cause, from the data.** Moon fixes ISO 50, 1/640 s: the sunlit-moon rule, right for the moon and for
daylight. A room at about 200 lux is 8 to 9 stops darker than a sunlit surface, so at that exposure nothing
in it reaches the sensor: the saved frame's brightest pixel, at 160 px wide, is 0.022 of white. Nothing
checked whether anything sunlit was in view before the fixed exposure was used, and the shutter's 2 s timer
used the plan taken at the press.

## Options

1. **Say "no moon found" and save nothing.** It answers the review's words, but the person pressed the
   shutter and gets no photo. Samsung's moon mode never refuses a shot.
2. **Check the saved frame and shoot again in auto.** Always correct, but costs a second 10x capture (2 s
   to frames on the S25) and still writes the black merge's work first.
3. **Chosen: decide from the viewfinder before the shot, as Samsung does.** Moon keeps its sunlit
   exposure only while the viewfinder shows something as bright as a sunlit surface; otherwise it runs
   auto exposure and says "No moon in view: normal exposure". A bright disc on a dark field in auto
   exposure brings the sunlit exposure back ("Moon in view: exposure set for the moon").

## Design

`domain/capture/MoonGate.kt`, fed from the viewfinder copy Smart Auto already uses (320 px, about three
times a second), only while Moon is the working photo preset.

- **Under the sunlit exposure** (`MoonView.underSunlit`, 160 px wide): lit pixels are above 0.12 of white.
  Lit if the largest 8-connected lit blob has 3 px or more (a thin crescent at 10x has 8 or more). If the
  lit area is under 2% of the frame and 90% of it is clipped, it is a light source: a lamp's core clips at
  the moon's exposure, the moon's craters are designed not to.
- **Under auto exposure** (`MoonView.underAuto`): a moon is a blob above max(0.6, 4 x median) of 3 px to
  15% of the frame (about 30x on the 5x lens) while the frame's median is under 0.3 (a night sky; a lit
  room's median is about 0.45). Single-pixel stars do not count.
- **Steadiness** (`MoonGate`): two readings in a row flip it, so a cloud or a bird does not; the first
  reading after Moon is picked decides at once, so an early press in a room is already a normal photo. A
  lamp reads as a moon in auto and as a light at the sunlit exposure; each such bounce doubles the moon
  readings needed (up to 30, about 10 s) and two readings without a disc clear it.
- A reading counts only once the camera runs the exposure the gate chose (within 3% of ISO 50 and 1/640 s,
  or auto exposure running), so a frame from the previous preset never decides.
- After the 2 s timer the shutter uses the plan as it stands then (same preset), so a change during the
  countdown is in the photo.
- Daylight stays on the sunlit exposure, which is correct for it. The preset's caveat now says "With no
  moon in view, Moon takes a normal photo."
- Self-test: a black, flat Moon frame (mean under 6, spread under 3) is now a P1 warning ("Saved black:
  nothing bright was in view..."); the moon on a black sky still has spread and stays a remark.

## Check

`MoonGateTest` (8 tests): a room at the moon's exposure reads nothing lit; the moon, a hazy moon, a
crescent and daylight read lit; a lamp reads as a light; in auto the moon on a night sky is found and a lit
room with a lamp, or stars, are not; the first room frame turns Moon to auto at once and two moon frames
turn it back; 20 s of a lamp flips the exposure at most 8 times; only Moon in photo mode changes. The
self-test verdict test fails on the old code (expected WARN, was PASS).

On his phone's photos (160 px): PRE-SHOT-44 (the black Moon frame) reads **nothing lit**, so the gate goes
to auto exposure; PRE-SHOT-45, 46 and 50 (5x, 1x, night) read **no moon** in auto, so ordinary scenes never
turn the sunlit exposure on. No moon photo of his exists yet; the moon cases are synthetic frames sized to
the moon at 10x (9 px across). The wiring in CameraViewModel and CameraScreen is Android code: it builds
in CI and needs his phone run (Moon indoors: a normal photo and the message; Moon at the real moon: the
sunlit exposure).

Cost: one 160 px luma pass and a flood fill per reading: 0.54 ms for both readings on the desktop JVM (best of 20 x 100), so a few ms at most on the phone, only while Moon is picked.

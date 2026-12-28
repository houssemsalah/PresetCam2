# Dehaze (1.23.26)

## Problem (Dec 25 full run, review 5/10)
- +100 darkened a clear photo by a third (chart mean 124 to 104) and contrast fell past +50
  (std 74.1 at +25, 70.7 at +100).
- The grey ramp broke into steps: largest step 6.65x a normal one at +100.
- -100 laid a milky veil that moved the chart by 66 levels.
- White came out grey (248) because a highlight shoulder was switched on for Dehaze.

Cause: the dark-channel haze map reads bright neutral surfaces (white walls, grey ramps) as thick
haze, the linear haze model then darkens them, and a "never darker than 65%" floor took over over
most tones. Where the model crossed back over that floor, the ramp got a kink. The haze map alone
cannot tell a white wall from fog.

## Design
Two steps, both pixel-local and mirrored line for line in DevelopKernel and DevelopShaders.

1. **The photo's own haze floor**, in linear light, because haze adds light.
   - `DevelopAnalysis.veil`: the 2nd percentile of the dark channel, in perceptual units.
     A clear photo has true blacks somewhere, so it reads near 0. Haze lifts even the darkest
     parts, so a hazy photo reads its veil.
   - +a removes `s(2-s) * 0.98 * veil` (linear), with s = a. Eased, so +50 already takes three
     quarters of it away.
   - The join at the floor is a soft max, rebased so black stays black and white stays white.
   - Skin is spared 70% of this step: a face filling the frame can itself be the darkest 2%
     (DevelopEngineTest.dehazeDoesNotTurnSkinMurky keeps the face within 0.7 stop).
2. **The local veil** from the haze map, in perceptual units: a black level
   `0.3 * a * (0.35 + 0.65 * (1 - t))`, scaled down by `(1 - veil)` where step 1 already did
   the work. It is a black-point stretch that keeps white fixed, with shadows kept at least 55%
   of their perceptual brightness. This is what gives a clear photo some depth at +100 without
   darkening its whites.

Colour: luminance leads; half of the per-channel result is blended in (less on skin), clamped to
±20% of the luminance-only result, as before.

-a: a perceptual veil of the haze colour, `min(1.4 * black level, 0.6)`.

The Dehaze headroom term was removed: Dehaze can no longer push anything past white.

## Proof
- DehazeTest (CI-safe): six checks, all six fail on 1.23.25.
  - Contrast never falls as Dehaze rises on a clear chart, and +100 adds contrast.
  - A clear chart loses at most 19 levels of mean at +100 (was 20.3; now 18.1).
  - The grey ramp's largest step is at most 2x at +50, +100 and -100 (was 5.41x and 6.65x).
  - The chart under real haze (linear, t = 0.55): +100 brings it from 92 to 21 levels RMSE from
    the clear chart (was 60), contrast back to 95% (std 69.9 of 73.6).
  - White stays white at +100 (255, was 248).
  - -100 is a veil, not a white-out: 32 levels (was 66), contrast kept at 83%.
- On your photo PRE-SHOT-11 (with haze added in linear light): +100 lands 22 levels RMSE from the
  clear original (old code: 69). Gate image: gate-1.23.26/dehaze-before-after.png.
- Self-check cases dehazeUp and dehazeDown compare GPU to CPU at start-up. The self-check
  analysis sets a haze floor of 0.45 so the floor step runs on the GPU too.

## Limits
- A photo whose darkest 2% is a dark grey on purpose (a faded matte look) loses that matte at +100.
  That is what Dehaze is for, and Lightroom's does the same.

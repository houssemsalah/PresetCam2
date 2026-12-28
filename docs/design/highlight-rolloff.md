# Highlight roll-off for Exposure, Highlights and Whites

## Problem
The Dec 25 review rated Exposure 5/10: "+2.5 already clips; +5 clips 73%. No highlight
roll-off." Measured on 1.23.25:

- On a 0..255 grey ramp, +1 EV sent 37 steps to 254 or more, +2.5 sent 111, +5 sent 192.
- On his photos, +1 EV clipped 35% of the portrait (PRE-SHOT-21) and 39% of PRE-SHOT-39.
- Highlights +100 turned pure white into 251, darker than grey 240 (253).

The shoulder existed, but its curve `1 - (1 - s)^p` with a large power saturated just past
the knee, so everything a little brighter than white became white. Highlights + eased its lift
off by 60% over the top tenth, steeply enough to reverse the tone order.

## Design
- `DevelopKernel.rollOff`: an extended Reinhard curve past the knee. Slope 1 at the knee, and
  it lands exactly on white at the brightest value the sliders can make (white times every
  gain, `DevelopUniforms.shoulderWidth`), still rising there. Bright detail keeps its steps.
- Highlights + eases off the top by `HIGHLIGHTS_UP_TOP` (0.3 over 0.8..1): gentle enough that
  the order of tones is kept. The shoulder's white point uses that eased lift, so pure white
  stays 255.
- GLSL mirror: `shoulder()` with `uShoulderWidth`.

## Proof
ExposureRollOffTest (fails on 1.23.25, passes now): ramp steps at 254+ are 8 at +1 EV, 37 at
+2.5, 127 at +5; white stays 255 for seven brightening settings; no grey comes out darker than
a dimmer one beyond the one-step dither; below the knee exposure is still a plain gain.
On his photos, +1 EV clips 0.1% of the portrait (was 35%) and 0% of PRE-SHOT-39 (was 39%).
Gate image: gate-1.23.26/exposure-rolloff-before-after.jpg. GPU: self-check cases
exposureRollOff, highlightsUp, gradeEnds.

## Limits
At +5 EV most of a normal photo still sits near white, as in any editor; it now holds faint
gradation instead of a flat 255.

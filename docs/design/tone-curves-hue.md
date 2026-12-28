# Tone curves keep colour (Lights, Darks, Highlights, Shadows, "All")

## Problem
Dec 25 full run review: Lights and Darks shifted hue (skin went pink, greens brown), rated 5/10.

## Cause
All curves (the profile's base curve, the four parametric sliders, the "All" curve, and the Red,
Green and Blue curves) were folded into one table per channel and applied to R, G and B separately.
A curve that is not a straight line through the origin changes the ratio between channels, so it
changes hue and saturation: a light skin tone (R high, B low) gets its G and B lifted more than R
by Lights +100 and moves toward pink.

## Design
The curves now run in three stages, in the order a photo editor applies them:
1. The profile's base curve, per channel (part of the profile's look; unchanged).
2. The parametric sliders and the "All" curve on brightness: every channel gets the gain the curve
   gives the pixel's luminance, so hue and saturation stay. A grey gets exactly the curve.
   Where the gain would push the brightest channel past white, it eases off from 0.85 with a tanh
   roll-off rather than clipping that one channel. Only when the curve's target brightness nears
   white (from 0.8) does the colour fade toward white to reach it, because only white is that bright,
   so a curve that takes highlights to white still does.
3. The Red, Green and Blue curves, per channel (they are meant to change colour).

The GPU reads a 256 x 3 float texture (one row per stage) with stage flags; the CPU reference and
the shader share the constants (CURVE_KNEE, CURVE_WHITE_FROM). The editor's curve display still uses
the composite table.

## Results (CurveHueTest, OKLab hue change vs the default)
| Edit | Before | After |
|---|---|---|
| Lights +100, light skin | 42.3 degrees | 0.2 |
| Darks +100, light skin | 14.0 | 0.0 |
| S curve on All, light skin | 14.7 | 0.2 |
| Lights +100, sky / orange | 4.3 / 6.3 (first fix try) | 0.2 / 0.2 |
| Lights -100, light skin | | 1.1 |

Saturation now rises slightly with Lights +100 (skin chroma 0.075 to 0.083) instead of falling.
A light yellow lifted by Highlights and Lights +100 stays a visible cream (chroma 0.049 at L 0.94)
instead of bleaching. A light orange taken to white by the "All" curve still turns white.

## Checks
- CurveHueTest (7 tests; 3 failed on the old code).
- DevelopSelfCheck case "curveStages" (all three stages at once) for the GPU against the CPU at start-up
  and in the emulator's DevelopGpuCheckTest.

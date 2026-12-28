# Clarity that works on texture and stays halo-free at edges

## Problem
Dec 25 phone run (app 1.23.24): editor Clarity +100 barely changed the photo (DEV-073 score 87 to 90).
Measured locally on the four sample photos at 1024 px (mid band = box r2 minus box r24, luma RMS):
+100 added only 3% local contrast on the rocket photo.

## Cause (measured, not guessed)
The halo guard eased Clarity off by the guided filter's slope `clarityA`, through the edge calm shared
with Highlights/Shadows (0.08 to 0.45). On real texture that slope is high too: median 0.34 on the
rocket photo, so the calm removed about three quarters of Clarity on most pixels.
Loosening the calm alone brought the halo back: the rim peaks a radius or two off a big edge
(about 30 px), where the box-smoothed slope has already fallen to about 0.4, the same as texture.
No threshold on the slope separates the two.

## Design
- New analysis plane `DevelopAnalysis.clarityEdge`: the clarity slope's largest value within twice
  the filter radius, box-smoothed over one radius (`nearbyMax`). It stays high exactly where the
  halo was drawn, and stays low on texture (0.3 to 0.45 against 0.75 for a two-stop step).
- Clarity's own calm reads that plane: full strength below 0.5, none above 0.75 (`clarityCalm`).
  The tone tools keep their own edge rule unchanged.
- The local difference is soft-limited to about 0.35 stops (`CLARITY_DETAIL * tanh(d / CLARITY_DETAIL)`),
  so a step bigger than texture cannot spill.
- Clarity eps 0.25 to 1.0 (a smoother base layer), CLARITY_UP 2.3 to 4.5.
- GPU: the plane is a new R32F texture `uEdge` on sampler unit 5, on the guide grid; the shader reads it
  outside any branch (the emulator translator issue) and mirrors the kernel line for line. The start-up
  probe now also writes the edge value (kind 1, third channel) so a wrong read shows up by itself.

## Results (CPU reference, which the GPU check compares against)
| | coffee | astronaut | rocket | chelsea |
|---|---|---|---|---|
| before, +100 | +21% | +8% | +3 to 12% | +49% |
| after, +100 | +35% | +7% | +37% | +97% |
| after, +50 | +19% | +3% | +19% | +51% |
| after, -100 | -8% | -1% | -9% | -18% |

Astronaut is a smooth studio photo with little texture, so a small change there is right.
Hard edge (EdgeRimTest, 0.02 to 0.55 step): worst rim 0.4 levels at +100 and 0.1 at -100 (limit 3).

## Tests
- `ClarityTextureTest`: +100 must lift a synthetic texture's mid band by 25% or more (old code: +5%,
  new: +142%); -100 must soften it 8% or more; +50 must give 35 to 75% of +100's effect.
- `EdgeRimTest`: rim limit 3 levels at both ends; the shader must use the same calm, edge plane and
  detail limit.
- Emulator `DevelopGpuCheckTest`: GPU against CPU on the self-check image, including the new texture.

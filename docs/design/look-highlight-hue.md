# Looks keep their hue near white (supervisor's looks follow-up, R1-R4)

## Problem

The supervisor's measurement for the looks item: "hue drift <= 3 deg OKLCh near white outside
skin through every LUT". Measured on 1.24 before this change, pale colours (OKLab L 0.80-0.97,
chroma 0.02-0.10, every 5 degrees of hue, skin left out) under each look, exact grade against
the look's own colour before the highlight ceiling:

| Look | worst turn | median (C >= 0.04) |
|---|---|---|
| Rich | 17.1 deg | 1.5 deg |
| Cool | up to 32 deg (99th percentile through the LUT) | |

On his photos (1200x1600 from the full-size PRE-SHOT files), pale areas (walls, a white shirt,
a pale sky) turned against the look's own hue by a median of 3 to 26 degrees: Cool and Vivid
pop turned the wall behind him in PRE-SHOT-33 cyan (24 and 21 degrees), True tone turned
PRE-SHOT-34's pale wall 23 degrees.

## Root cause

1. **The highlight ceiling capped channels one by one.** R1's ceiling lets each channel use
   only part of its own room above the photo (`ceiling(src, wanted)`), so a look cannot push
   a highlight into clipping. A channel near 1 has almost no room and loses most of its push;
   a channel lower down keeps most of it. The pushes shrink by different amounts and the hue
   turns: Golden on a pale blue wall kept its blue cut but lost most of its red push and went
   yellow (hue 59 to 85 degrees). This was the whole error at L >= 0.9.
2. **The LUT was read trilinearly.** Between lattice points trilinear reads mix 8 corners,
   including corners off the grey axis, so a grey between two grey lattice points picked up a
   tint, and pale colours near a steep part of the look took the neighbours' hue (Cool 99th
   percentile 9.1 deg, Warm film 95th percentile 2.0 deg).
3. **Greys kept a tint at grey lattice points** for the signature presets (keepNeutrals): the
   OKLab round trip left the three channels about 1e-7 apart, which rounded to different
   8-bit levels (Flat log, one level).

## Options

1. **Keep the per-channel ceiling, lower the look's push near white.** Fewer turns, but every
   look loses colour in every highlight, and the turn still happens wherever a channel meets
   its ceiling first.
2. **Keep the look's hue exactly everywhere (first version).** Of the colours with the look's
   OKLab hue whose channels all stay inside their ceilings, take the one nearest the look's own
   colour. Fixed every pale colour (median 0.5-1.3 deg on all 30 renders), but on a strong
   colour keeping the hue can cost more than the turn it saves: under Golden the highlight of
   the yellow bottle in PRE-SHOT-13 went from (254, 238, 170) to a darker grey
   (211, 197, 166), 0.12 of lightness lost to save a turn of 0.017. Rejected.
3. **Keep the hue near white, pick by closeness above it (chosen).**
   - Near white (the photo's colour and the look's both under chroma 0.10) the hue is always
     kept, as in option 2. A few degrees on a wall read as a cast over the whole area, which a
     colour-distance measure does not see: a plain distance picked the per-channel result for
     many pale colours and brought turns of 10-34 degrees back.
   - From chroma 0.16, both results are measured against the look's colour (lightness and
     chroma differences, a turn of hue weighted 2x, as CIEDE2000 weights hue above chroma) and
     the closer one is kept, blending smoothly where the two tie (cost ratio 0.8 to 1.25) and
     between 0.10 and 0.16. The photo's chroma counts as well as the look's, because the look's
     own roll-off asks for a pale yellow (0.05) on a bottle that is strongly yellow (0.16).
   - Lightness may drop at most 0.15 to keep colour.
   - Result: the bottle keeps its colour and light (253, 236, 170); a pale blue sky under Vivid
     pop (131, 151, 201) keeps its blue (121, 160, 228) where the per-channel ceiling turned it
     cyan (112, 165, 228).

   Every limit is the per-channel ceiling or the exact part of the room, whichever is higher,
   so no channel gets nearer white than R1 allowed and R1's gradation is kept.

For the LUT read:

1. **Bigger trilinear LUT (49 or 65 points).** 3-6x the bake time and still mixes off-axis
   corners into greys.
2. **Tetrahedral read (chosen),** the standard of film and grading tools: four corners on the
   diagonal through the cell, so a grey reads only grey-axis points. Same 33-point LUT, four
   texture reads instead of eight in the shader (`lookLut` in FilterShaders.kt), and the CPU
   twin (`LutBaker.sample`) does the same. Cool 99th percentile 9.1 to 4.7 deg, Golden 4.7 to
   2.8, Soft glow 6.6 to 4.0; greys exactly grey between lattice points.

For grey lattice points: when the source is exactly grey and neutrals are kept, the three
channels are set to their mean.

## What is left, and why it is not hidden

Through the 8-bit LUT, the rarest pale colours still turn a few degrees: 99th percentile 4.5
deg (Cool) at chroma 0.04-0.06. These are colours with almost no colour, where rounding to 8
bits alone turns 1 in 100 by 1.5 deg. A bigger LUT does not remove it (Golden at 65 points: 3.4
deg) because it sits where the look rotates hue near the grey axis, and a lattice cell there
spans tens of degrees of hue. Measured as how far the colour moves (OKLab, one visible step is
about 0.02), the 99th percentile is under 0.005 and the worst 0.010. The test bars are set on
that, with median <= 0.5 deg and 95th percentile <= 1.5 deg.

## Numbers

Exact grade, pale colours, every colour look: worst turn <= 0.6 deg (bar 2.0).

His photos, pale areas, hue against the look (median / 95th percentile), before -> after:

| Photo | Cool | Golden | Soft pastel | True tone | Vivid pop |
|---|---|---|---|---|---|
| PRE-SHOT-13 | 25.7/29.5 -> 0.9/2.2 | 13.9/19.3 -> 1.6/3.1 | 10.0/15.9 -> 0.5/1.6 | 13.2/27.9 -> 0.7/2.5 | 17.3/24.3 -> 0.7/2.9 |
| PRE-SHOT-19 | 19.3/26.9 -> 0.5/1.8 | 2.4/21.5 -> 0.4/2.7 | 7.6/14.3 -> 0.9/2.4 | 9.1/22.4 -> 0.5/2.2 | 15.5/22.5 -> 0.4/1.2 |
| PRE-SHOT-20 | 11.2/17.5 -> 0.4/1.5 | 6.1/12.2 -> 0.4/1.3 | 6.8/12.4 -> 0.5/1.3 | 5.9/13.8 -> 0.5/1.9 | 7.7/10.4 -> 0.5/1.1 |
| PRE-SHOT-22 | 11.7/19.4 -> 0.5/1.6 | 7.4/21.8 -> 0.6/2.0 | 11.5/14.1 -> 0.5/1.5 | 13.7/25.2 -> 0.8/2.8 | 3.4/17.9 -> 0.4/2.4 |
| PRE-SHOT-33 | 23.7/28.1 -> 0.6/1.9 | 9.7/13.2 -> 1.0/2.4 | 12.7/15.8 -> 0.5/1.8 | 2.9/19.3 -> 0.8/3.0 | 21.0/25.4 -> 0.7/2.2 |
| PRE-SHOT-34 | 11.3/28.5 -> 0.6/2.9 | 16.2/21.6 -> 0.8/2.5 | 4.2/9.2 -> 0.5/1.5 | 23.1/28.9 -> 1.0/3.0 | 7.6/9.7 -> 0.6/1.3 |

Newly clipped pixels: 0 before and 0 after on all 30 renders (R1 holds). Bottle highlight
under Golden (4159 px, photo median (254, 228, 104)): before (254, 238, 170), after
(253, 236, 170).

Look distances from Natural (LookLutTest): True tone 3.995, average 6.997. Of the old 4.1 and
7.02, the hue error was 0.1 and 0.02; the bars move to 3.95 and 6.95 with the reason in the
test.

## Bake time

The hue-keeping ceiling searches lightness and colour for every bright lattice point the
per-channel ceiling touched (84% of Bright's points), so a bake went from 20-35 ms per look to
up to 930 ms (all 18 looks: 488 ms before, 7653 ms after, desktop JVM, 4 cores). Options:

1. Bake smaller LUTs. Rejected: 33 points is already the floor for the near-white hue (the
   GPU numbers above).
2. Cache baked LUTs on disk. Workable, but it adds a cache to invalidate on every recipe
   change and does nothing for the first start.
3. Make the search cheaper and split the bake across cores. Chosen:
   - skip the search where the per-channel ceiling moved no channel by a tenth of an 8-bit
     level (nothing can turn there);
   - compare against the limits in linear light (limits decoded once, not one power per
     test; encoding is monotonic, so the answer is the same);
   - where grey fits, bisect straight for the least colour removed instead of scanning;
   - 16 golden-section steps and 10 bisection steps (1/1024 of the colour), down from 28 and 12;
   - blue slices interleaved across up to 4 threads (cores minus one), each with its own
     buffers, so the LUT is bit-identical however it is split (`aSplitBakeIsTheSameAsOnePass`,
     and a hash of all 36 LUTs matches the one-pass bake).

All 18 looks now bake in 434 ms (worst look 42 ms) on the same machine, against 488 ms before
the hue fix. The search changes moved his 30 renders by at most 1 level on 2.8% of pixels. The GPU
numbers above are unchanged; the photo table is measured on the final renders (the pale-area
hue is sensitive to 1-level changes at low chroma: worst median 1.6, worst 95th percentile 3.1,
against 1.3 and 3.4 with the slower search).

## Tests

`LookHighlightHueTest`:
- `theHighlightCeilingKeepsTheLooksHue`: exact grade, pale colours, worst turn <= 2 deg. Old
  code: Rich 17.1 deg.
- `paleColoursKeepTheLooksHueThroughTheGpuLut`: 8-bit atlas read as the shader reads it;
  median <= 0.5 deg, 95th percentile <= 1.5 deg, OKLab hue shift 99th percentile <= 0.005,
  worst <= 0.010. Old code: median 1.5 deg; trilinear read: Warm film 95th percentile 2.03.
- `brightColoursNeverLookFurtherFromTheLookThanBefore`: from chroma 0.16, no bright colour is
  more than 25% further from the look than the per-channel ceiling took it (the tie blend);
  the bottle keeps its yellow and light; the Vivid pop sky turns <= 1 deg. The hue-everywhere
  version fails it.
- `aSplitBakeIsTheSameAsOnePass`: every look, with and without keepNeutrals, baked on one
  thread and on four is bit-identical.
- `greysStayGreyBetweenLatticePoints`: keepNeutrals LUT, 8-bit, 1001-step grey ramp, channel
  spread <= 1e-6. Trilinear: Rich 0.00196.

Sheets (his photos stay out of the repo):
`/mnt/project-files/presetcam/gate-1.24.0/looks/hue/` (8 before/after sheets with 1:1 crops of
the palest area, plus the bottle close-up with the rejected version).

The shader change compiles only on device and in CI; it was not run through a GLSL validator
here.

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
  - A clear chart keeps its mean within 6% and its 99th percentile within 2% at +50 and +100
    (1.23.27; 1.23.26 lost 7.9% at +50).
  - The grey ramp's largest step is at most 2x at +50, +100 and -100 (was 5.41x and 6.65x).
  - The chart under real haze (linear, t = 0.55): +100 brings it from 92 to 21 levels RMSE from
    the clear chart (was 60), contrast back to 95% (std 69.9 of 73.6).
  - White stays white at +100 (255, was 248).
  - -100 is a veil, not a white-out: 32 levels (was 66), contrast kept at 83%.
- On your photo PRE-SHOT-11 (with haze added in linear light): +100 lands 22 levels RMSE from the
  clear original (old code: 69). Gate image: gate-1.23.26/dehaze-before-after.png.
- Self-check cases dehazeUp and dehazeDown compare GPU to CPU at start-up. The self-check
  analysis sets a haze floor of 0.22 so the floor step and the blend of depth curve and black
  level run on the GPU too.

## 1.23.27: clear photos (second review of 1.23.26, B3)
- Measured on PRE-SHOT-11 (clear, 1000 px wide): 1.23.26 at +100 took the mean from 108.4 to 84.3
  (-22%), the 99th percentile from 197 to 179, and lowered contrast (std 58.9 to 57.8). The gate
  text said a clear photo stayed bright; it did not.
- Cause: the local veil was taken off as a black level, (p - b) / (1 - b) in perceptual units,
  which lowers every tone below white by up to b (0.3 at +100). On a clear photo the haze map
  still reads haze in bright flat areas, so b stayed large.
- Fix: the photo's own haze floor decides how the veil comes off. Clear (floor 0.1 or less): a
  depth curve p - 0.55 b (1 - p)^3 that deepens the darks and holds mid-tones and whites. Hazy
  (0.35 or more): the black level as before. In between, a blend.
- Result on PRE-SHOT-11 clear at +100: mean 102.4 (-5.5%), 99th percentile 196.8 (-0.2%), contrast
  up (std 63.5). Hazy copy at +100 unchanged: 11.3 RMSE from the clear original.
  Gate image: gate-1.23.27/dehaze-clear-and-hazy-orig-old100-new100.jpg.

## Limits
- A photo whose darkest 2% is a dark grey on purpose (a faded matte look) loses that matte at +100.
  That is what Dehaze is for, and Lightroom's does the same.

## 1.23.28: haze judged per region (design note, before code)

**Fault (supervisor, 1.23.27 review).** `k = hazeDepth(veil)` and `g = hazeFloor(a, veil)` read one
global veil, the 2nd percentile of the whole photo's dark channel. A landscape with a clear
foreground and hazy distance has a low global veil (the foreground holds the darks), so k ≈ 0 and
g ≈ 0 everywhere and the distant haze only gets the depth curve. Worked example at p 0.75, t 0.5,
+100: 1.23.26 gave 0.687, 1.23.27 gives 0.748 (less haze taken away). A regression for partial haze.

**Options.**

1. *Per-region veil (chosen).* Split the haze grid into tiles of max(32 px, short side / 16) of the
   photo, take each tile's 2nd percentile of the dark channel, interpolate tile centres to the grid,
   and refine with the guided filter (guide = perceptual luma of the grid). Store the guided
   coefficients (A, B) on the grid, not the values, so every full-resolution pixel evaluates
   `veil_local = A·Y + B` from its own luma: the veil follows the skyline at pixel resolution
   (fast guided filter, He & Sun 2015), the same way the tone map already works. Per pixel:
   `k = hazeDepth(veil_local)`, `g = hazeFloor(a, veil_local)`, `b = hazeBlack(a, t0)·(1 − veil_local)`.
2. *Derive k and g from the per-pixel transmission t0.* Pure dark-channel prior. Rejected: t0 comes
   from a 1.2% patch, so a bright white wall or white shirt in a clear foreground reads as haze
   (the known dark-channel failure on bright objects) and would be darkened. A tile's 2nd
   percentile is robust to that because the tile still holds darks.
3. *Global veil plus a spread measure* (scale k by how much the dark channel varies). Rejected: it is
   still one number per photo, so it cannot treat the foreground and the distance differently and
   cannot pass the depth-graded test.

**Sky guard (my addition, for your verdict).** A sky tile has no darks, so its 2nd percentile is
high and option 1 alone would take a large floor out of a clear blue sky (sky ≈ airlight, t ≈ 0.05),
darkening it far more than any distant ridge. Where the transmission says the pixel is almost all
airlight, nothing can be recovered anyway (only noise is amplified). So on the grid, before the
guided filter: `veil_cell = mix(veil_global, veil_tile, smoothstep(0.12, 0.3, t_cell))`. The guard is
folded in before the guided filter, so it also follows the skyline at pixel resolution; applying it
after, with a bilinear t0, would leave a dark band about one grid cell (≈ 11 px on 4080 px) wide in
the sky above every ridge.

**GPU parity.** The haze texture goes from R32F (t) to RGBA32F (t, A, B, unused); the shader reads
the same texel it already reads and evaluates `A·Y + B`, with Y = encoded luma
`toSrgb(luminance(linear))`, computed identically in DevelopKernel. DevelopSelfCheck and
DevelopGpuCheckTest get the new channels. Cost: one guided filter on the ≤360-cell grid and a sort
per tile, under 5 ms on the phone; one extra pow per pixel in the shader.

**Proof planned.**
- Depth-graded haze test: a textured clear scene hazed in linear light with t from 1.0 at the bottom
  to 0.4 at the top. At +100 the top third recovers ≥ 70% of the RMSE gap to the clear scene, and
  the clear bottom third keeps its mean within 6%. It must fail on 1.23.27.
- A clear blue sky over a ridge, hazed only at the ridge: the sky's mean moves no more than with
  1.23.27, and the skyline rim (any band brighter or darker than both sides by more than 3 levels)
  is ≤ 2 px wide.
- Existing tests stay green: clear photo keeps its brightness, uniform haze, GPU vs CPU check.
- A real landscape with distance haze at 100%: tiles at the skyline and in the distance.

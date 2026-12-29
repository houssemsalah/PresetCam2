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

## 1.23.28: as built (supervisor's Dehaze bar)

**Model.** Per-region veil with the fast guided filter, `(A, B)` stored on the haze grid (RGBA32F,
read with texelFetch), so each pixel's veil is `A·Y + B` from its own luma. Haze evidence `E` is a
smoothstep of the normalised spread `(p90 − p2) / (A_Y − p2)` of the linear dark channel, with the
airlight's smallest channel as `A_Y`. The photo's own noise comes off that spread first (in
quadrature, 4.2 σ for the 2nd to 90th percentile span and 2.0 σ for the colour spread), with σ per
brightness slice read from the analysis grid itself: the lower tenth of the tiles' neighbour-
difference noise in that slice. Without it, grain on a flat pale wall near the airlight (little
room below it) read as full evidence, the wall was taken for haze, and the clearing changed across
it: EdgeRimTest's dark hair against a light wall got a 7.4-level rim (now 2.9; limit 4). A part
tile at the right or bottom edge joins the one before it, since its last cell averages fewer photo
pixels and is noisier. The physical inverse (`clearByModel`) is used only in
proportion to `E`; with no evidence the gentle depth curve does the work, so a clear photo is left
nearly as it is.

**Noise.** Noise is measured per brightness bin (8 bins) at analysis. The detail Dehaze adds is
capped at `G = max(BUDGET / σ, 1.4)` times the noise of that bin, and the base's own noise (the
part its σ4 blur leaves) is lifted by the base's clearing slope `kb`, read by a finite difference
0.02 up the base's tone. The two add as variances, so the detail gain is
`sqrt(max(G² − (kb · share)², 1))`: the base's noise takes its share of the budget first.

**JPEG blocks (DEV-MIX-07).** At frame scale 1 with Dehaze on, `BlockGrid.detect` reads bands of
11 rows every 64 rows and finds the 8×8 grid's phase per axis from the gradient-corrected step
over flat ground; `Deblock` then spreads each step up to 6 levels as a ramp over the 8 pixels
across the edge, only where both sides are flat (slopes up to 4 levels). It runs on the encoded
pixels before noise reduction and everything else, in passes DEBLOCK_H and DEBLOCK_V on the GPU
(reusing two textures that are only written after decode), and the start-up check has a case for
it at grid phase (3, 5). Photos without a grid (any never-compressed source, resampled previews,
any frame scale but 1) skip it.

**Proof (JVM, CPU reference; the GPU is held to the same pixels by the start-up check).**

| Check | Bar | 1.23.28 |
|---|---|---|
| Depth-graded haze, top third recovered | ≥ 70% | 70.6% |
| Clear bottom third, mean drop | ≤ 6% | 2.5% |
| Blue skies (90,150,230) and (40,110,220), pale, deep | recovered ≥ 70% | 82.6 to 84.2% |
| Overcast / sunset | ≥ 70% | 81.4% / 72.9% |
| Dense fog t 0.15 / t 0.3 | ≥ 70% | 74.8% / 86.2% |
| Grey ramp at E 0, 0.25, 0.5, 0.75, 1: largest 8-column step | ≤ 2× mean, never falling | 1.25× to 1.29×, never falling |
| Flat hazy noise, dark region (luma / perceptual / red−green) | ≤ 1.5× | 1.36–1.44 / 1.35–1.37 / 0.83–1.22 |
| Flat hazy noise, bright region | ≤ 1.5× | 1.31–1.33 / 1.21–1.24 / 0.89–0.91 |
| Noise on texture | grows no more than the texture | passes |
| Noisy photo, haze cleared | ≥ 60% and ≥ 0.75× clean | 63.8–72.0% (clean 72.4–88.0%) |
| JPEG quality 30 sky blockiness before / after Dehaze +100 (baseline JPEG round trip in the test) | cut ≥ 60% | 0.53 → 0.08 / 1.71 → 0.16 levels |
| Texture moved by block smoothing | < 0.5 levels | 0.03 levels |
| Camera-quality JPEG (q95) moved | < 0.3 levels | 0.12 levels |
| Sharp edge, dark against light, flat sides (EdgeRimTest) | rim < 4 levels | 2.9 levels (was 7.4 before the noise fix) |
| Grain on a flat pale wall (DehazeByRegionTest) | evidence < 0.05 | passes (0.85 without the noise fix) |

Phone timings come from self-test case ENG-06 (haze analysis, block search at 12 MP, full-size
develop with and without smoothing, preview develop) on the next phone run.

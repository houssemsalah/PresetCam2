# Noise reduction and Sharpen that follow the photo's own noise (ledger T1)

## Problem

Review of 1.23.24 (T1): "Sharpen and Noise reduction barely visible". Measured on four
full-size photos from the run (PRE-SHOT-20 daylight, 21 portrait, 45 at 5x, 50 night) and on a
synthetic chart with known noise:

| Tool, old code | Result |
|---|---|
| Noise reduction 40 (default) | removes only 14-32% of flat-area noise (68-86% left) |
| Noise reduction 100 on a clean chart | keeps only 36% of real texture and 75% of edge contrast |
| Sharpen 30 (default) | grows flat-area grain by 23-53% for +33-50% edge contrast |

## Root cause

1. Noise reduction was one guided filter at a single radius with a fixed `eps`. It does not
   know how noisy the photo is: on a clean photo `eps` is too large (texture is flattened at
   high amounts), on a noisy one too small (noise passes as "detail"). One scale also cannot
   reach the coarse, blotchy noise of digital zoom: on the 2x and 5x photos the noise at
   2-4 px scale is 1.3-1.4x the 1 px noise, where white noise has 0.2-0.5x.
2. Sharpen's noise gate used a fixed floor (`NOISE_FLOOR`), so on any photo noisier than that
   floor it sharpened the grain as if it were detail.

## Options

1. **Tune the single-scale guided filter** (bigger `eps`, bigger radius). Cheap, but the
   trade stays global: any setting that cleans the 5x photo flattens the daylight one, and
   blotches larger than the radius stay.
2. **Self-guided filter with noise-adaptive `eps`.** Measures noise and scales `eps` per
   brightness. Prototype: 54-66% noise left at 40 with texture 89-93%. Better, still one
   scale, so digital-zoom blotches survive.
3. **Multi-scale wavelet shrinkage driven by a measured noise profile (chosen).** An à trous
   B3-spline wavelet splits luma into three detail levels plus a base. A noise profile gives
   the noise of each level at each brightness (8 bins). Each coefficient is kept by a local
   Wiener gain `max(0, E - (kσ)²) / E`, where `E` is the local energy of that level, plus a
   small grain floor so low amounts look natural rather than plastic. This is the structure
   used by camera ISPs and by Lightroom/darktable-class denoisers: noise is removed where it
   is, at the scale where it is, in proportion to how strong it is.

Option 3 wins because it is the only one that (a) adapts to each photo and each brightness,
(b) reaches the coarse noise of digital zoom and (c) leaves a clean photo nearly untouched.

## Noise measurement

`NoiseSampler` reads every second pixel of every second row with full filter context, bins
it by the smoothed brightness, and takes the 5th percentile of each level's local energy.
That percentile is calibrated once against white noise run through the same windows, so the
estimate is unbiased on pure noise and texture cannot inflate it (texture only adds energy,
and the low percentile comes from the flattest areas). Coarse levels are bounded between
the white-noise ratio and 1.5x / 1.2x the finest level, from the digital-zoom measurements
above. On the chart the estimate is within 5% of the true noise; a noise-free chart reads the
floor. On the photos: 45 (5x) 3.2-5.2 levels, 20 daylight 0.5-2, 50 night 0.5-1, 21 portrait
0.5-1.5.

The editor measures the whole photo once, band by band with overlapping bands, and every
band uses that one profile, so bands cannot disagree and no seam appears.

## Sharpen

The gate is now `smooth(1.5σ, 3.5σ, |detail|)` with σ the measured pixel noise at that
brightness: detail clearly above the noise is sharpened fully, detail inside the noise is
left alone.

## Results (synthetic chart, exact ground truth)

| | Old | New |
|---|---|---|
| NR 40: flat noise left at σ 1 / 2.5 / 8 levels | 68% / 72% / 86% | 19% / 20% / 21% |
| NR 40: edge contrast kept | 95-104% | 97% / 92% / 75% |
| NR 100: flat noise left | 25-44% | 9-10% |
| NR 40 / 100 on a clean chart: texture kept | 78% / 36% | 89% / 72% |
| NR 100 on a clean chart: edges kept | 75% | 97% |
| NR 40 on 2x-zoom blotchy noise: noise left | 85% | 42% |
| Sharpen 30: flat-grain growth at σ 1 / 2.5 / 8 | +23% / +46% / +53% | +3% / +5% / +6% |
| Sharpen 30: edge contrast gain | +33-50% | +30-32% |
| Sharpen 30 on a clean chart: edges / texture | +32% / +17% | +33% / +21% |

Known trade-off: at very low noise (σ 1 level) Noise reduction 40 keeps 75% of fine texture
(old 79%); the error in textured areas is about the same as leaving the photo alone. At σ 2.5
and 8 it is clearly better than the old filter (texture-area error 74% / 42% of the noisy
input, old 80% / 88%). Colour noise is a separate tool and still uses a fixed `eps`; on the 5x
photo some colour specks remain after luma noise reduction. Making Colour noise use the same
profile is the follow-up.

## Second round (reviews of the first rebuild)

The first rebuild left three problems, each measured on the chart or his photos.

1. **Heavy-noise edges.** At σ 8 Noise reduction 40 kept only 75-77% of edge contrast. Root
   cause: the per-level Wiener gain sees one level at a time, and at σ 8 the finest level of a
   real edge is inside the noise. Fix: an inter-scale guard. Where the parent (coarser) level
   has energy well above its noise (`smooth(2σ, 5σ)`), the child level keeps its detail.
   Rejected: lowering `k` (also keeps noise in flat areas, 21% → 34%). After: edges 93-100% at
   σ 1/2.5/8, flat noise left unchanged (19-21%).
2. **Speckle left inside letters.** A 3x3 local Wiener (Lee) pass at `0.35·a·σ` cleans what
   the wavelet leaves around strokes. Its variance is the spread around each pixel's own local
   mean; the textbook `E[x²] − E[x]²` cancels in floats to rounding noise that depends on
   where a render band starts, and the band test caught a 0.056-level seam.
3. **Sharpen too weak on real photos** (+4-12%). Rebuilt as a multi-scale wavelet sharpen:
   detail per level gated by `smooth(1.2², 3², E/σ²)`, level weights 0.6/1/1, gain 3, then a
   halo clamp to the 3x3 range ± 30%. Chart: edges +44-46%, flat grain +0-2%. His photos:
   +18-32% edge contrast, flat noise 102-111% of the photo.

## Colour noise

Problem: the old tool smeared colour across same-brightness edges (a red-on-green edge with
equal luma) by 54-84 columns over 3 edges at every amount, and read blotchy 2x-zoom colour
noise as too small to remove.

Root causes, from data:
- Its guided filter used luma alone as the guide. Where two colours have the same luma the
  guide is flat, so the filter averages straight across the edge.
- The noise meter measured chroma per pixel with a 5% quantile. Blotches 8-10 px across have
  low per-pixel deviation, so the meter under-read the 5x photo by about 2x.

Options:
1. **Wavelet shrink on cb/cr** with the measured chroma σ. Removes fine specks but leaves the
   10 px blotches (they sit in the coarsest level, where shrink would also flatten real colour).
2. **Amplitude gate** on the averaged change (tried four versions: mean-shift, narrow pass,
   coherence gate, higher gates). None can tell a 10 px blotch from a real 10 px colour edge
   by amplitude: either blotches stay or edges bleed.
3. **Colour-guided filter** (He et al., 3-channel guide = luma, cb, cr). A real colour edge is
   an edge in the guide itself, so the filter cannot average across it; noise is removed by
   per-channel regularisation `(12·σc)²`, set from the measured chroma noise. **Chosen**: it is
   the only option that removes blotches and keeps edges, and it needs no amplitude gate.

Details: the coefficients are computed at half size (fast guided filter) and applied at full
size with the raw colour as guide, so kept colour keeps its exact pixel position. The meter
now measures chroma deviation averaged over 2x2 at half size (blotch scale), and is capped at
1.3x the luma noise so a scene made only of colour texture (confetti, foliage) is not read as
noise. 13 of his photos measure 0.10-1.09x, all below the cap.

| | Old | New |
|---|---|---|
| Same-luma colour edge, columns wrong over 3 edges, σ 0/2, amount 50/100 | 54 / 84 | 0 |
| Same, σ 6, amount 50 / 100 | 54 / 84 | 2 / 32 |
| Flat colour noise left, σ 6, amount 100 | 0.26 | 0.17 |
| 5x photo (PRE-SHOT-45), flat colour noise at 100, cb / cr (photo 2.56 / 1.49) | 1.23 / 0.76 | 1.25 / 0.72 |
| Clean colour-texture chart, mean colour change at 100 | 14.0 levels | 2.2 levels |
| Clean photos 20/21/50 at 100, mean colour change | | 0.36-0.46 levels |

## Speed

Desktop JVM, one thread, 1536x2048. Faster `Raster.boxBlur` (vertical pass with a running
sum per column, same arithmetic, 50 → 10 ms on 3 MP) and min/max filters (132 → 73 ms) pay for
the extra work.

| Step | Old | New |
|---|---|---|
| Noise profile | 453 ms | 447 ms |
| Noise reduction 40 | 293 ms | 248 ms |
| Sharpen 30 | 297 ms | 279 ms |
| Colour noise 100 | 689 ms | 594 ms |

## Before/after on his photos

100% crops (Original; Noise 40 before/after; Noise 100 after; Sharpen 30 before/after) and
200% crops of the 5x and night shots are in
`/mnt/project-files/presetcam/gate-1.24.0/tools/` (kept out of the repo).

## Tests

`NoiseAdaptiveDetailTest` (11 checks with `NoiseProfileTest`) builds the chart with exact
noise. Run against the old code, all five checks that do not need the new API fail
(flat noise left 69%, full strength leaves 27%, clean texture 79%, blotchy noise left 85%,
Sharpen grain +23%). `bandsMatchTheWholeImage` checks that 64-row bands with `padFor` give the
whole-image result.

Second round: `NoiseAdaptiveDetailTest` now needs edges ≥ 90% at σ 8 (first rebuild 77%) and
Sharpen grain ≤ 2% with edges ≥ 38% (first rebuild 3-6% and 27-29%); both fail on c2c59b4.
`ColourNoiseTest` (4 checks): colour stays on its side of a same-brightness edge (old 54
columns, fails), colour noise and blotchy colour noise are removed inside each colour, and a
clean colour-texture chart keeps its colours (old 14.0 levels, fails). 200% sheets of photo,
previous and new for Noise reduction 40/100, Sharpen 30 and Colour noise 50/100 on the 5x text,
Jeff, portrait and night shots: `gate-1.24.0/tools/t1_*.jpg`.

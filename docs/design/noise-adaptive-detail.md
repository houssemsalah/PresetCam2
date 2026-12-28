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

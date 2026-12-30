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

## Third round (image reviewer IQ19, review of f83b109)

The image reviewer measured the second rebuild on four gate crops (photo smoothed, top 3% of
gradients as structure, 40% flattest pixels for grain, overshoot past the photo's 5x5 range
by more than 6 levels near edges) and asked for two changes. I rebuilt that measurement and
match its numbers on f83b109 to the decimal.

1. **Noise reduction loses lettering in heavy noise.** On the 5x crop (dark lettering, heavy
   slightly blotchy noise) it kept 85.8% of structure at 40 and 69.2% at 100; the bar is 90%
   and 80%, with no more grain and the other crops no worse.
   Root cause: the strokes are 8-16 px wide, so their detail sits mostly in the coarsest
   wavelet level. The inter-scale guard protects a level through its parent, and the coarsest
   level has none, so at 100 its Wiener gain removed stroke detail with the noise. A scene of
   such strokes in such noise reproduces it (old: 75% / 57%).
   Options (crop numbers are jeff at 40 / 100, grain in brackets; f83b109 85.8 [32.3] / 69.2 [19.4]):
   - Grandparent guard on level 0 plus a weaker local pass at edges plus a lower guard step:
     92.4 [46.1] / 80.3 [39.6]. Meets the edge bar but leaves twice the grain. Rejected.
   - Guard every level with the base's slope: 93.3 [32.9] / 86.3 [20.8], but the test chart
     showed it keeps grain on any brightness ramp (a sky gradient: 31% left at 100 against 10%),
     because a slope is not an edge. Rejected.
   - **Give the coarsest level the base's next wavelet level as its parent** (step-8 blur of the
     base, local energy over 9x9, against 0.9 x the coarsest level's noise, same `smooth(2, 5)`
     step). A ramp has no energy at that level, so gradients are still cleaned; strokes and
     broad edges do. Chosen: 92.0 [32.9] / 86.0 [20.8]. The noise threshold was swept
     (0.25-2.0 x): lower keeps grain, higher gives back the edge loss.
   Cost: the render band reads 20 more rows of context; Noise 40 takes 317 ms on 3 MP (300
   before), Noise 100 362 ms (267).
2. **Sharpen 30 too strong, with halos.** +24-40% structure and overshoot on 9-45% of near-edge
   pixels; the bar is +15-20%, overshoot at most 5% (the bricks no worse than c2c59b4's 28%),
   grain at most +10%, and full strength kept at the top of the slider.
   Root cause: the halo allowance (30% of the 3x3 range) was the same at every slider
   position, so even 30 could push edges past their own range; the finest level also added
   most of the edge crunch at low settings.
   Options (crops at 30, edge / overshoot):
   - Strength curve `a^1.5` alone: +14-29% / 3-35%. Halos stay. Rejected.
   - No allowance at all plus a weaker finest level: +12-21% / 0-7.5%, but 100 loses its bite
     (+25-32% instead of +39-54%). Rejected: full strength must stay.
   - 5x5 range for the clamp: +14-23% / 0-10%, and 100 grows to +58-74% with more halo. Rejected.
   - **Halo allowance that grows with the slider (`a³`) and finest-level weight 0.4 (was 0.6).**
     Chosen: at 30 +15.9 / +22.2 / +15.1 / +19.2% with overshoot 0.1 / 0.4 / 0.0 / 6.4% (bricks
     well under 28%), grain 97.5-108.4%; at 100 the same as before (+39-54%).

| Gate crop (reviewer's measures) | f83b109 | Now | Bar |
|---|---|---|---|
| jeff Noise 40, structure / grain | 85.8% / 32.3% | 92.0% / 32.9% | ≥ 90% |
| jeff Noise 100 | 69.2% / 19.4% | 86.0% / 20.8% | ≥ 80% |
| text Noise 40 / 100, structure (grain) | 94.3 (39.0) / 83.1 (26.3) | 97.7 (40.0) / 92.4 (29.4) | no worse |
| portrait Noise 40 / 100 | 100 (52.0) / 99.1 (40.3) | 100 (52.4) / 99.8 (41.0) | no worse |
| bricks Noise 40 / 100 | 100 (99.7) / 100 (98.7) | 100 (99.8) / 100 (99.5) | no worse |
| Sharpen 30 structure, jeff / text / portrait / bricks | +24 / +38 / +29 / +40% | +16 / +22 / +15 / +19% | +15-20% |
| Sharpen 30 overshoot | 9.2 / 34.4 / 24.7 / 44.7% | 0.1 / 0.4 / 0.0 / 6.4% | ≤ 5% (bricks ≤ 28%) |
| Sharpen 30 grain | 103-146% | 98-108% | ≤ 110% |
| Sharpen 60 structure / overshoot | +36-49% / 22-52% | +21-31% / 0-25% | |
| Sharpen 100 structure | +39-54% | +39-54% | full strength kept |

Text at +22% is two points over the +20% top; the other three sit inside. Text keeps 3 points
more grain at Noise 100 (29.4% against 26.3%) because its strokes are now kept with their
texture; its structure rises 83% → 92%.

Sheets (200%, photo / f83b109 / now, for Noise 40 and 100 and Sharpen 30, 60 and 100) are
`t1r3_*` in `/mnt/project-files/presetcam/gate-1.24.0/tools/`.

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

## Colour speckle after Noise reduction (image reviewer IQ18)

Problem: with Colour noise at 0, Noise reduction cleaned the luma and left every bit of the
photo's colour speckle, which then stood out on the smoothed surface (5x lettering and Jeff
crops). Measured as the a/b high-pass deviation on the 40% flattest pixels, as a share of the
photo's: 98-100% left at Noise reduction 40 and 100.

Root cause: Noise reduction works on luma only (`encodedLuma`); colour was never touched unless
the user also added Colour noise. Lightroom and the phone pipelines always clean colour noise
along with luminance noise (Lightroom's Color slider defaults to 25 under any Luminance value).

Options:
1. **Add a Colour noise step to the edit list when Noise reduction is added** (editor level).
   Rejected: the editor renders partial step lists (a pending step alone, the steps after the
   last AI step), so a step chosen from the list it is given would double up or go missing, and
   it lives in the Android editor files the hub changes.
2. **Lower the Colour noise slider's floor** (no 0). Rejected: it changes a tool the user can
   already set and still leaves Noise reduction alone dirty for anyone who sets it to 0.
3. **Noise reduction carries its own light Colour noise pass** (`AdjustPlan.colour`). **Chosen**.
   The pass is the existing colour-guided Colour noise filter, so colour edges and clean colour
   detail are kept the same way. It runs on the same band first: Colour noise keeps luma
   exactly and Noise reduction moves luma only, so the two read the band as if drawn alone and
   bands still match the whole image. A Colour noise step the user adds later measures the photo
   after this pass, so it removes only what is left.

Strength: half the Colour noise tool (its default, 50) at Noise reduction 40 and below (fading
in with the luma pass under 25), rising to the full tool at 100, where the luma is cleanest and
leftover colour stands out most. 75 and 100 at the default were tried: 100 at 40 moves a clean
colour-detail chart 2.2 levels, twice the luma pass's own change.

| | 992dcb6 | Now |
|---|---|---|
| Colour speckle left, 5x lettering / Jeff, Noise reduction 40 | 98% / 100% | 65-72% / 63-64% |
| Same at 100 | 98% / 100% | 42-53% / 34-35% |
| Portrait and night (0.3-0.5 level colour noise), at 40 / 100 | 97-102% | 84-105% / 83-102% |
| Luma: edges kept and flat noise left on all four crops | | identical |
| Synthetic grey with 4-level colour noise left, 40 / 100 | 100% | 53% / 7% |
| Clean colour-detail chart, mean change at 40 / 100 | 1.0 (f83b109, luma only) | 1.2 / 2.3 levels |
| Clean photos: wide-area colour shift (σ 8, 99th percentile) at 100 | | 0.4 levels |

Speed: Colour noise spent most of its time upsampling eight full-size coefficient planes.
`Raster.upsample` now works out its column taps once (52 → 8 ms on 3 MP, bit-identical to
`Plane.sample`), and the colour filter samples its coefficients inside its last loop instead of
making full-size planes. Colour noise 100 on 3 MP: 590 → 210 ms. Noise reduction now includes
that pass: 362 → about 590 ms, less than Noise reduction plus Colour noise cost before (950 ms).
Every gate render is pixel-identical before and after the speed changes.

Sheets: `gate-1.24.0/tools/iq18_{jeff,text,por,night}_NOISE_REDUCTION_{0.4,1}.jpg`, photo /
992dcb6 / now at 200%, with a colour-only view (luma flattened, colour 4x) under each.

## Sharpen past 30 (image reviewer IQ23)

The reviewer measured Sharpen 60 / 100 on the night bricks (PRE-SHOT-50 crop): the flattest 40%
of the crop kept 122% / 166% of its fine detail while the edges only got +25% / +42%, and 29% /
62% of near-edge pixels overshot by more than 6 levels. The ask was a noise-aware gain above 50,
with flat grain at most 115% at 60 and 130% at 100.

**Root cause, from data.** It is not noise. On this crop the profile's noise is 0.8 / 0.5 / 0.7
levels at the three wavelet scales (it matches the cleanest 24 px windows of the crop to within
0.3 levels), and the flattest 40% has a median energy of 8-14 times that noise, so the gate
passes it at 0.57-0.65 on average and fully on its brick texture. That "flat" ground is soft
mortar lines and brick surface: 78% of its fine-detail energy sits on structure with a
coherence over 0.6. Two things then push it up past 30. The gain grows with the slider like any
detail, and the halo allowance grows with the slider's cube: at 30 it is 0.027 of 0.3 x range +
2.5 levels, which keeps faint texture inside its own 3x3 range (107% grain); at 100 it is the
whole 0.3 x range + 2.5 levels, so texture a few levels high can grow by half again.

**Options.**
1. Raise the noise gate with the slider (the literal ask): rejected. Even with the gate at 5x
   its 30 setting (6-16 sigma) flat grain at 100 only fell from 159% to 150%, because the
   texture sits far above the noise. On noisy photos the gate already holds grain at 103-111%.
2. Send the gain past 30 to lines by structure-tensor coherence: rejected. Grain at 100 fell
   only to 153%: the mortar is coherent, so the mask let most of it through.
3. Chosen: Lightroom's Masking. Up to 30 nothing changes. Past 30, the extra gain goes in full
   to edges and a quarter of it to flat ground and texture, with an edge mask read from the
   gradient of the luma blurred over 2 px (full from 4 levels per pixel, none under 2). Its
   threshold is the larger of 2 levels and half the coarsest scale's noise, so a noisy photo
   needs a stronger edge. The halo allowance follows the gain each pixel actually gets, so
   flat ground keeps the tight bound of 30-40 while edges keep the slider's full bite. Masking
   the gain alone left grain at 144%; the bound is what holds it.

**Results (my reading of the reviewer's method on the 384 px gate crops, old = 4359345).**

| Crop | Sharpen | Edges old / new | Flat grain old / new | Overshoot >6 lv old / new |
|---|---|---|---|---|
| night bricks | 60 | +25% / +24% | 120% / 110% | 4.5% / 4.4% |
| night bricks | 100 | +42% / +39% | 159% / 120% | 56% / 52% |
| text 5x | 100 | +39% / +36% | 109% / 103% | 35% / 31% |
| jeff | 100 | +39% / +36% | 111% / 103% | 26% / 24% |
| portrait | 100 | +33% / +26% | 113% / 104% | 17% / 14% |

Sharpen 30 is bit for bit the IQ19 tuning on every crop. My grain reading is 2-7% under the
reviewer's on the same crop (120% vs 122%, 159% vs 166% at old 60 / 100), so 120% here leaves
room under 130%.

**What it costs.** Faint and thin lines (under 25 levels across two pixels) no longer double at
100: on the chart they get +54% where the old code gave +110%, which is what read as crunch on
the bricks; real edges get +53% (old +56%). Portrait edges at 100 drop from +33% to +26%,
mostly skin and hair texture that iPhone and Samsung also hold back. Halos at 100 are still
the slider's intended bite on strong edges (52% on the night crop); cutting the allowance to a
third took edges at 100 down to +30%, so I left it.

**Tests.** `sharpenPastThirtyGoesToEdgesNotToTexture` measures the reviewer's structure /
grain on the chart at 0.5 / 1 / 2.5 levels of noise and needs grain at most 115% / 130% at 60 /
100 with edges ordered (4359345: 118% / 157%, fails). `sharpenKeepsItsFullStrengthAtTheTopOfTheSlider`
now splits real edges (at least +50% at 100, old +56%) from faint and thin lines (+40% to +80%,
old +110%, fails). Sheets: `gate-1.24.0/tools/iq23_{night,text,jeff,por}_SHARPEN_{0.6,1}.jpg`
(photo, 4359345, new, at 200%).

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

Third round: `noiseReductionKeepsLetteringInHeavyNoise` draws 8-16 px strokes in 14-level
blotchy noise and measures them the reviewer's way; it needs 79% / 67% structure at 40 / 100
(f83b109: 75% / 57%, fails) with grain no higher than before. `sharpenAtThirtyIsAModerateCrispWithoutHalos`
needs +6% to +30% edges and a halo past the local 5x5 range on at most 2% of edge pixels at
σ 1/2.5/8 (f83b109: +44-46% and 6-10%, fails). `sharpenKeepsItsFullStrengthAtTheTopOfTheSlider`
needs 30 < 60 < 100 and at least +60% at 100 (split into real edges and faint lines by IQ23, below). The ramp failure of the rejected slope guard was
caught by the existing `noiseReductionAtFullStrengthStillRemovesMoreThanAtDefault`.

IQ18: `ColourNoiseTest.noiseReductionAlsoTakesTheColourSpeckle` needs at most 60% / 15% of a
4-level colour noise left at Noise reduction 40 / 100 (992dcb6 leaves 100%, fails);
`noiseReductionKeepsAColourfulPhotosColours` bounds the change on a clean colour-detail chart
(1.5 / 2.5 levels); `noiseReductionBandsMatchTheWholeImageInColour` checks bands with the new
pad; `RasterUpsampleTest` checks the faster upsample is `Plane.sample` bit for bit.

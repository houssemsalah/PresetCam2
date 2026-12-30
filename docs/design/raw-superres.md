# RAW multi-frame super-resolution (IQ3 step 2)

Image reviewer's 1.23.24 baseline, ledger IQ3: the 25 MP option saved an enlargement with no real
detail. Step 1 (8af59f8) saves every photo at the lens's own size until a merge passes the chart
bar on that lens (`SuperResGate.PASSED`, empty). Step 2, this note: the RAW merge that would earn a
place there, the chart test that judges it, and its verdict. **Verdict: no lens passes yet, so
step 1 stays and nothing is enlarged.** The merge is built and tested in `domain/raw/superres` but
not wired into capture.

## Step 1: save at the lens's own size (8af59f8)
- Problem: the 1.23.24 Hi-Res / Smart super-resolution saved 25 MP (4330 x 5774) from 12.5 MP lenses
  and up to 18x enlargements of crops; the reviewer measured no detail beyond the lens's own size on
  any of them (Q 0.11 to 1.27, staircase and stipple texture).
- Cause: `HiResPolicy` allowed Hi-Res on every native lens stop, and `StackProcessor` read the lab's
  super-resolution flag on its own, so an enlargement needed no proof.
- Design: `SuperResGate.PASSED` lists the (lens, input) pairs that pass the chart bar below; Hi-Res
  and the lab flag enlarge only there (empty: nowhere). The Size control and Settings say what the
  lens gives ("Hi-Res: 12M on this lens", not "25M HR").
- Proof: the chart table below (the old JPEG merge reads MTF50 0.426 and star 0.470, under plain
  Lanczos 0.461 / 0.512). Tests `HiResPolicyTest.lensesWithoutAPassedChartTestSaveAtTheLensSize`,
  `noLensIsEnlargedFromJpegFrames` (HI_RES on the old code), `HiResSizeLabelTest` ("25M HR" on the old
  code), and `SuperResChartTest.theGateListsExactlyTheLensesThatPassTheChart`.
- Sheet: gate-1.24.0/superres/iq3_chart_main_seed1_300pct.png.

## What the phone allows
The S25 Ultra gives apps at most 4080x3060 (3x and front 4000x3000) on every lens, RAW included
(probe of Dec 18). More detail can only come from several frames: hand shake moves each frame by a
fraction of a photosite, so together they sample the scene more finely than one frame does.

## Pipeline (pure Kotlin, JVM-tested)
1. **Frames** (`RawDevelop.prepare`, `BurstFrame`): each DNG black-levelled, lens-shaded and
   white-balanced with the reference's neutral, kept as a 16-bit Bayer mosaic (1/8192 steps, 2 bytes
   per photosite). No demosaic, no denoise: the merge works on photosites.
2. **Noise** (`BurstNoise`): the DNG's noise profile per colour in balanced units. Balancing divides
   a colour's signal by its gain, so its shot slope divides by the gain and its read noise by the gain
   squared: red and blue are noisier than green at the same level.
3. **Alignment** (`BurstAlign`): quad-averaged grey of reference and frame, low-passed (Gaussian
   sigma 1 quad) so the Bayer pattern's aliasing does not pull the fit; exposure gain from each whole
   frame's mid-tones; an integer search on the coarsest of up to five pyramid levels, then a dense
   six-parameter affine Gauss-Newton fit (Lucas-Kanade) with Huber weights, coarse to fine. Hand
   shake over a 50 ms burst is a global motion (shift plus a tiny roll); moving objects are left to
   robustness, not to the motion model. The affine is sampled into the existing `OffsetField`.
4. **Robustness** (`Robustness`): per reference quad, the aligned frame's colour against the
   reference's, normalised by the per-colour noise plus the reference's local variance (texture
   forgiven, dilated over 3x3 quads so a long edge is not rejected because the interpolated window
   reaches one quad further), mapped to 0..1 and eroded 5x5 so a moving object's border goes too.
5. **Merge** (`KernelMerge`, Wronski et al. 2019): each output pixel gathers every frame's photosites
   of each colour within reach through anisotropic Gaussian kernels steered by the reference's
   structure tensor, weighted by robustness; the kernel shrinks with detail and grows with noise.
   Brightness is then sharpened lightly (0.6, clamped to the neighbourhood: no halo) and cored by the
   noise model.
6. **Develop** (`RawDevelop.finish`): Lumora's own colour, tone and highlight path at the output size,
   reading the merge a 64-row strip at a time.

Gates inside the merge (`RawSuperRes.merge`), each falling back to a merge at the lens's own size:
fewer than 4 usable frames; mean robustness under 0.6; frame phases covering the 2x2 Bayer cell worse
than 0.75 photosites (tripod or strong stabilisation: nothing to recover).

## Chart test (`SuperResChartTest`)
`ChartLab` simulates each lens from its probe numbers (pitch, f-number, OIS): diffraction plus
0.7 um of aberration, a full photosite box, RGGB with daylight gains, shot and read noise, 10-bit
codes written as real DNGs, 8 frames on a random walk of 0.8 photosites per frame with OIS (2.0
without) and 0.02 degrees of roll. The reference is the same optics integrated over output-sized
pixels, noise-free. Both sides run production code (`RawDevelop.develop` + Lanczos-3 for the
single photo, `RawSuperRes.develop` for the merge) at 1.5x per side (12.5 MP to 28 MP).

The bar, on three bursts (seeds 1 to 3), every part on every burst:
- MTF50 (ISO 12233 slanted edge) at least 1.15x Lanczos, **both measured without sharpening**.
  Capture sharpening alone moves the single photo's MTF50 from 0.33 to 0.46, more than the bar, so
  comparing sharpened numbers would reward halos, not detail;
- Siemens star resolved to a smaller radius (sharpened and unsharpened);
- lower RMS error against the reference than Lanczos (both);
- a smaller text line read by template correlation, and no line read worse;
- the shipped merge with no more overshoot, flat-patch noise or false colour than the shipped
  single photo, and the merge's own gates letting the burst through.

The test asserts that `SuperResGate.PASSED` equals the harness's verdict, so the list cannot claim a
lens the chart does not pass, nor miss one that passes.

## Results (1.5x, 8 frames, unsharpened unless marked)
| Burst | Lanczos MTF50 | Merge MTF50 | Gain | Star (L / M) | RMS (L / M) | Smallest text (L / M) | Verdict |
|---|---|---|---|---|---|---|---|
| Main, seed 1 | 0.334 | 0.393 | +17.7% | 0.479 / 0.576 | 0.0248 / 0.0192 | 2.5 / 2.5 (shipped 3.5 / 2.5) | passes |
| Main, seed 2 | 0.333 | 0.391 | +17.4% | 0.500 / 0.562 | 0.0253 / 0.0200 | 3.5 / 3.0 | passes |
| Main, seed 3 | 0.335 | 0.379 | +13.2% | 0.500 / 0.576 | 0.0253 / 0.0203 | 3.5 / 2.5 | **fails MTF50** |
| 3x, seed 1 | 0.229 | 0.222 | -3% | 0.371 / 0.377 | 0.0084 / 0.0082 | 4.0 / 4.0 | fails |
| 5x, seed 1 | 0.239 | 0.232 | -3% | 0.383 / 0.390 | 0.0088 / 0.0087 | 3.5 / 3.5 | fails |
| Ultra-wide, seed 1 | 0.276 | 0.276 | 0% | 0.426 / 0.442 | 0.0118 / 0.0125 | 3.5 / 3.5 | fails |
| Front, seed 1 | 0.234 | 0.227 | -3% | 0.377 / 0.383 | 0.0086 / 0.0096 | 3.5 / 3.5 | fails |

Star is the finest spoke frequency still resolved (cycles per photosite at the smallest radius with 10% modulation; higher is further). Shipped versions on
the main lens, seed 1: Lanczos MTF50 0.461 with 24% overshoot, RMS 0.049, flat noise 0.0114, false
colour 0.19; merge 0.543 with 1% overshoot, RMS 0.019, flat noise 0.0041, false colour 0.06. The
old JPEG merge (the 25 MP of 1.23.24) reaches MTF50 0.426 and star 0.470, below plain Lanczos
(0.461, 0.512): it added no detail, as the reviewer found.

Reading:
- **Main lens: close, not robust.** +13 to +18% over seeds; more frames (12) give +16 to +17%, a
  sharper lens (0.4 um aberration) +22%, a softer one (1.0 um) +7%. The bar depends on an aberration
  only a real chart shot can measure. Two of five sampled OIS bursts (seeds 4, 5) also stayed at the
  lens's own size because OIS kept the frames on too few Bayer phases.
- **3x, 5x, ultra-wide, front: optics-limited.** Their lens blur is 0.6 to 0.8 photosites, so the
  sensor already samples everything the lens passes: no merge can add resolution there, and the gate
  keeps them at their own size for good, unless a phone chart shows sharper optics than the probe
  numbers imply.
- A merge cannot beat the photosite's own box response without deconvolution: the noise-free
  reference itself has MTF50 0.42 at this blur. Sharpening harder (1.0) reaches MTF50 0.60 but
  raises the error to 0.024, which is why it stays at 0.6.

## Runtime and memory (capture budgets, docs/QUALITY_STANDARD.md)
Desktop JVM, 4 threads, 2048x1536 x 8 frames to 3072x2304: alignment 0.36 s, robustness 0.44 s,
merge 5.5 s. Scaled to the phone's 12.5 MP (and a phone core about as fast), about 26 s against the
2.5 s shutter-to-saved budget: **about 10x over**. Frames take 25 MB each on the Java heap (200 MB
for 8, budget 400 MB for the whole app). Before shipping, the merge needs a GPU (or native SIMD)
port and frames in native buffers; the Kotlin stays as the reference the port is tested against.

## Rejected alternatives
- HDR+ tile search (integer block matching per tile): locked onto the chart's periodic detail, up to
  6.9 photosites wrong on the star and text.
- Per-tile Lucas-Kanade refinement on top of the global fit: followed interpolation error on clean
  edges by 0.5 to 1.4 photosites; the affine fit alone holds 0.015 to 0.036 RMS.
- Paper kernel parameters (kernel sizes as widths, stretch 4, shrink 2): smeared fine detail; the
  merge lost to Lanczos on star and text. Treated as variances with stretch and shrink 1.
- A green-only luma merge with colour from a wider kernel: worse error and more moire.
- Saving a larger photo on any lens now: it would be an enlargement presented as detail.

## What the phone must show
A RAW burst (8 handheld DNGs) of a printed slanted-edge and Siemens-star chart per lens, to measure
the real aberration and OIS spread. If the main lens is sharper than 0.7 um, the harness numbers
move toward +20% and the main/RAW pair can be proposed for `PASSED`, together with the GPU port that
brings the merge under budget.

## Phone self-test: every photo held to its lens's size
The 1.23.24 self-test passed the 25 MP Hi-Res photos: it only warned under 1 MP. Now every photo
case (CAM-*, PRE-SHOT-*) compares the saved pixels with the largest photo of the lens that served it
(`SizeChecks`, through `Verdicts.photo`): more than 1.05x the lens's pixels fails P1 ("Saved 25.0 MP
from a 12.5 MP lens: an enlargement, super-resolution has not passed the chart test on this lens")
unless that capture was allowed to super-resolve (`SuperResGate`). Metrics `lens_megapixels`,
`saved_to_lens_pixels`. Two new cases, CAM-HIRES-01 (1x) and CAM-HIRES-02 (3x), turn Hi-Res on for
their own photo only (every other case keeps the person's setting, and `restore` clears it).
Tests: `SizeChecksTest` (1.23.24's 5776 x 4336 from a 4080 x 3060 lens fails, the old verdict passed;
the lens's own size passes; CAM-HIRES asks for Hi-Res and fails an enlargement).

The phone run must show: CAM-HIRES-01 saved 3060 x 4080 (`saved_to_lens_pixels` 1.0), CAM-HIRES-02
3000 x 4000 from lens 6, and `saved_to_lens_pixels` at most 1.05 on every photo case. The chart
bursts listed above (printed chart, 8 handheld DNGs per lens) are what could later earn a lens its
place in `PASSED`.


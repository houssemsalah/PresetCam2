# Live Beauty preview: the viewfinder's Tone matches the saved photo

Ledger: T4 (Dec 25 review), supervisor L1.

## What the review said, and what the data shows

The review line reads "Live Beauty preview lacks Skin tone, Redness, Contour: preview must match
the saved photo". In the camera, Beauty has one slider for this, Tone (`RetouchSettings.evenTone`).
After capture it runs two steps on the photo: `RetouchEngine.evenTone` (brown patches, melanin)
and `FaceTone.reduceRedness` (red patches, haemoglobin). Those two are what the editor calls
Skin tone and Redness. Contour has no camera slider: it exists only in the editor, on a still
photo, so the viewfinder has nothing to show for it, and the camera's saved photo never gets it.

So the item is: the viewfinder's Tone must take out what the saved photo's Tone takes out, and
nothing else.

Measured on the self-test face with planted sun spots and red patches, paired as the beauty
self-test does (tool on the flawed face against the tool on the clean face, as a share of the
flaw):

| Tone | Saved photo, brown / red taken out | Viewfinder 1.23.27, brown / red |
|---|---|---|
| 25 | 34% / 46% | 0-3% |
| 40 | 56% / 72% | 0-3% |
| 100 | 70% / 77% | 0-3% |

What he saw while framing was not what Tone saved.

## Root cause

The viewfinder shader had no Tone of its own. `uEvenTone` only raised the strength of the spot
filter, a small dark-dot remover, which by design leaves patches larger than a pore alone.
Brown and red patches are larger than that, so they passed untouched. The saved photo measures
each patch against the face's own skin colour and moves it toward that colour in log-RGB along
the melanin and haemoglobin directions; the viewfinder had no face colour and no such step.

Building the port turned up four more defects, each found with the harness below:

1. Grain: the first port read the patch difference on a blurred copy, which turned the
   smoothing's leftover noise into blotches (+12% fine noise on deeper skin at 100).
2. Hair: the face colour came from nine points, three of them on the forehead. A fringe covers
   the forehead, so a third of the face colour was hair, and dark-yellow hair then passed as
   skin. At the left temple the hair lifted +4.5 L at Tone 100; the saved photo leaves it at 0.
3. Brows: the brows sit inside the area Tone works on, and the patch step read them as large
   dark patches and broke them into dashes.
4. Squiggles: the robust local baseline (the skin colour around each pixel, with outliers
   weighted down) could settle on either the skin or a nearby brow or fringe cluster. Where it
   flipped, the step drew hard-edged blotches and thin lines.

## Options

**A. Run the saved photo's Tone on the CPU for each viewfinder frame.** Exact by construction.
`evenTone` plus `reduceRedness` takes 200-250 ms on a 3 MP face, so even at a quarter size it
cannot keep 30 fps, and it would need ML Kit's face contours every frame. Rejected: the preview
would lag and stutter.

**B. Live ML Kit contours plus a CPU mask uploaded as a texture each frame, Tone on the GPU.**
The mask would be the saved photo's own polygon. Contour mode is several times slower than the
landmark mode the viewfinder runs now, its result arrives frames late, so the mask trails a
moving face, and the upload adds a copy per frame. Kept as a later option if the phone run
shows the face area below is not close enough on real faces.

**C. Port Tone into the viewfinder shader, with the face area built from the eyes and mouth the
live detector already gives (chosen).** One pass, no new detector, no upload. The risk is that
an area built from three points is not the saved oval and that a shader cannot see hair as the
saved mask does; both are measured below and closed with colour gates on the face's own colour.

## What changed (FilterShaders)

- Tone step: each skin pixel's log-RGB difference from a robust local baseline is split into
  melanin and haemoglobin shares, and the same share the saved photo takes out is taken out,
  scaled by the slider. Read on the source pixel, not on a blur (fixes the grain).
- Face colour: nine points on the cheeks, nose and chin, none on the forehead, combined
  robustly (a point far from the rest is weighted down). The same texels for every pixel, so
  they come from the texture cache. The baseline is anchored on this colour where the face is
  known, so it cannot settle on a brow or fringe (fixes the squiggles).
- Face area (`toneArea`): from the eyes and mouth, width 1.20 eye distances narrowing 0.30
  toward the jaw, top at 1.25 to 0.95 eye distances above the eyes, chin at 1.75 to 2.05
  eye-to-mouth distances. Matches the saved oval's reach on the sample (Y -0.78 to 1.89 eye
  distances).
- Brows (`browCut`): an ellipse above each eye, 0.38 by 0.10 eye distances, feathered (fixes the
  dashes).
- Hair (`hairless`): a pixel is kept as skin only if its hue is within about 7-13 degrees of the
  face colour, or it is not both darker and yellower than the face. Above the eyes a pixel must
  also be close in hue and brightness to count fully. Built on the face colour, so it follows
  the person's own skin.
- Darkness gate on the brightest channel, not luma, so red patches (low luma, high red) stay in.
- No face found: Tone does nothing, as in the saved photo.

Cost: 25 extra texture reads per skin pixel inside the face area: 16 on two rings for the local
baseline and 9 for the face points, which are the same texels for every pixel and so come from
the cache. No extra pass, no new detector, no upload.

## How it was checked

The shader text itself, as it ships, runs in a CPU OpenGL harness (llvmpipe, float textures)
on the self-test face and on two versions with the skin made deeper and paler, against
`RetouchEngine` on the same pictures. All differences are OKLab x100 (2 = visible).

Live against saved on the skin, and the share of each flaw taken out:

| Skin | Tone | Gap, mean | Brown, live / saved | Red, live / saved |
|---|---|---|---|---|
| sample | 25 | 0.68 | 34% / 34% | 44% / 46% |
| sample | 40 | 1.09 | 55% / 56% | 70% / 72% |
| sample | 100 | 1.49 | 69% / 70% | 71% / 77% |
| deeper | 25 | 0.48 | 33% / 38% | 41% / 43% |
| deeper | 40 | 0.75 | 53% / 60% | 65% / 68% |
| deeper | 100 | 1.15 | 67% / 75% | 80% / 78% |
| paler | 25 | 0.70 | 16% / 19% | 44% / 48% |
| paler | 40 | 1.15 | 28% / 36% | 69% / 75% |
| paler | 100 | 1.57 | 37% / 49% | 59% / 72% |

Outside the face at Tone 40, against Tone 0: sample 0.17% of pixels by more than 2, paler 0.00%.
Deeper 2.08%: the deeper picture was made by deepening only inside the saved mask, so it keeps
strips of the original light skin at the temple, ear and neck, which Tone rightly evens. It is
an artifact of the test picture, not hair or background. The hair band above the brows changes
by about 0 on the sample (it was +4.5 L at the left temple before the face points moved).

Lips move 0.01-0.07 (saved photo 0.18-0.49). Fine noise against the input: sample x0.92 to
x0.96 (saved x0.93 to x0.96), deeper x0.98 / x1.03 / x1.08 at 25 / 40 / 100 (saved x0.92 to
x0.96). Brightness bias on the skin +0.24 to +0.64 L.

Before and after: `gate-1.24.0/portrait/T4-tone-viewfinder-vs-saved-{sample,deeper,paler}.jpg`
(flawed, saved photo, viewfinder 1.23.27, viewfinder now, at Tone 40 and 100).

Regression test: `ToneLiveTest` (androidTest) runs the real shader through `FilterProgram` on the
device against `RetouchEngine`, on the sample at 25, 40 and 100 and the deeper skin at 40.
Limits: gap at most 1.0 / 1.5 / 1.9 at 25 / 40 / 100, each flaw's share within 0.15 of the saved
photo's, lips at most 1.0, fine noise at most x1.08, brightness bias within 1.5 L. On 1.23.27 the
share check fails on every case (0-3% against 34-77%). It needs adding to the device test list
in `ui-tests.yml`, which this thread does not edit.

## Supervisor's changes: the skin field (second round)

The review asked for the preview to sit within about half a step of the saved photo on every
skin, not 0.7-1.6. The first build's own data pointed at two causes, both proven in the harness:

- **The mask.** On the paler face the band above the brows (yellower than the cheeks, and on this
  face reaching into the light fringe) was cut by the shader's hue test for hair and its hairline
  gate: the live gate kept 0.17-0.35 there where the saved mask keeps 0.80, so the preview stayed
  0.27 L darker. The melanin take itself matched the saved photo to 0.002 there.
- **The baseline.** The typical skin a blotch is judged against, estimated from 16 ring taps and
  nine face points, sat 0.025 (ln) browner than the saved photo's masked blur.

Swapping the saved photo's own skin mask into the live shader (harness only) closed the gap to
0.17-0.27 on all four faces with lightness within 0.05. The question was how to get that mask,
and the saved photo's baseline, into a 30 fps preview.

**A. Approximate the saved mask in the shader** (a wider oval, a luma-relative hair test). Tried
in five variants: the best left the paler face at 0.44-0.67, because the saved mask is built from
whole-face statistics (median skin luma, a feathered polygon, roughness over fw/150) that one
pixel's taps cannot see. Rejected.

**B. The saved photo's Tone on the CPU every frame.** 200-250 ms on a full face. Rejected (lag).

**C. A skin field measured by the saved photo's own code, a few times a second, read by the
shader on the face's own frame (chosen).** While Tone is on, the live detector also returns the
face's outline (ML Kit contour mode, a second detector used only then). The frame it read
(384 px short side) goes with the outline to a background thread, which runs
`RetouchEngine.skinMask` and the first stages of `evenTone` and `reduceRedness` (refactored to
expose their planes, the saved output bit-exact unchanged) and samples five things onto a grid in
eye-distance units around the eyes (136 x 192 cells, 3.4 x 4.8 eye distances): the mask, the
typical skin, the redness field, and the zone colour. The grid rides on the steadied eye and
mouth points, so between measurements the field stays on a moving face. Each measurement eases
the kept field by 1 - exp(-dt / 250 ms) (`SkinFieldSmoother`); a new face, a Tone change or a
gap starts it fresh. The field is packed as one RGBA8 texture, two 16-bit channels per texel
(high and low byte, so the GPU's linear filter decodes to the linear mix), uploaded on unit 2
when it changes. The shader's field path drops the 16 ring taps; the per-pixel path stays for a
face with no outline yet or too small (under 40 px across the frame).

Why C over B-at-a-lower-rate: the shader still corrects each pixel at full resolution and full
frame rate, only the slow, smooth whole-face quantities come from the CPU, and those are exactly
the ones a shader cannot measure.

### How it was checked

CPU GL harness, the shipped shader text, with the packed field the app's own code measured on the
frame at detector size (`DumpField`), OKLab x100 on skin, viewfinder vs saved photo:

| face | Tone | gap (first build) | gap (now) | brown live / saved | red live / saved | grain live / saved | lightness |
|---|---|---|---|---|---|---|---|
| sample | 40 | 1.09 | 0.21 | 56 / 56 | 72 / 72 | 0.907 / 0.940 | -0.00 |
| sample | 100 | 1.49 | 0.26 | 71 / 70 | 76 / 77 | 0.889 / 0.926 | -0.00 |
| deeper | 40 | 0.75 | 0.17 | 58 / 60 | 67 / 68 | 0.933 / 0.934 | +0.03 |
| deeper | 100 | 1.15 | 0.19 | 73 / 75 | 78 / 78 | 0.919 / 0.921 | +0.04 |
| paler | 40 | 1.15 | 0.22 | 33 / 36 | 76 / 75 | 0.910 / 0.941 | -0.07 |
| paler | 100 | 1.57 | 0.28 | 46 / 49 | 72 / 72 | 0.891 / 0.929 | -0.09 |
| paler, even edge | 100 | - | 0.28 | 49 / 51 | 71 / 70 | 0.898 / 0.937 | -0.08 |

("Paler, even edge" spreads the complexion change past the mask's feather, so no darker band is
left at the outline: the result is the same, so the paler face's gap is not a test artifact.)

Flicker on a still face, 20 frames with fresh sensor noise (sigma 0.008) and 1.5 px landmark
jitter, the points steadied by `FaceSteadier` as on the phone, Tone 100, change of the Tone
correction from one frame to the next: per-pixel path p95 1.82, blotch-scale (15 px) p95 0.37,
max 1.70, face mean 0.061; skin field p95 0.49, blotch-scale p95 0.10, max 0.26, face mean
0.002. Without the steadier the field would flicker at 0.25 (the grid would follow raw jitter).

Unit tests (`SkinFieldTest`): on the detector-size frame the field's mask is 0.015 off the saved
mask on the full photo, the band above the brows is kept at 0.77 (saved 0.77; the old live gate
0.17-0.35), the typical skin is within 0.004-0.006 ln and the zone colour within 0.0003; the
packing decodes within half a 16-bit step and filters linearly; the smoother eases by 1 - 1/e in
250 ms and restarts on a new face, setting or gap; a moved face gives the same field in its own
frame; no field without an outline, with Tone off, or under 40 px. The saved photo's Tone output
is bit-exact before and after the refactor on all four test faces.

Device test (`ToneLiveTest`): the field measured as the viewfinder does, on the sample (25, 40,
100), deeper and paler faces (40, 100): gap at most 0.5, each flaw's share within 8 points of the
saved photo, lightness within 0.3, grain within 0.06 of the saved photo's change; the per-pixel
path keeps its old limits. The first build fails the new limits on every case (gap 0.68-1.57).

Measurement time on the desktop JVM: 80-160 ms per field (370 x 412 frame). On the phone it runs
on a background thread at most every 120 ms; a slower phone just measures less often.

Before and after: `gate-1.24.0/portrait/T4-skin-field-{sample,deeper,paler}.jpg` (flawed, saved,
first T4 build, now, at 40 and 100) and `T4-skin-field-*-forehead-2x.jpg` (above the brows at 2x).

## What is left

- On the phone only: the frame rate with Tone on (one and three faces), the contour detector's
  time per frame, the field's measurement time and heat over a few minutes, and a turned head
  (30-45 degrees) and a hand on the cheek. The field is per face for the largest face only, as
  the live tools are.
- A finding from this work, for the saved photo itself: its skin mask counts a light, smooth
  fringe inside the face outline as skin (it tells hair from skin by darkness and roughness only),
  so Tone evens a blonde fringe toward the skin colour. The live preview now shows the same.
  Logged as its own item; a fix in the saved mask reaches the preview with no shader change.
- Paler skin's brown share at 100 is 3 points under the saved photo's (46 vs 49).

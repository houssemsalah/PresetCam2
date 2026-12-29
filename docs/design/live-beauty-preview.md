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

## What is left

- Paler skin at Tone 100: the viewfinder takes out 37% of the brown and 59% of the red, the
  saved photo 49% and 72%. The saved photo's mask has a wider fine-skin reach on pale skin than
  the colour gates allow. At 25 and 40, where the presets sit, the gap is 3-8 points.
- Deeper skin at Tone 100 adds 8% fine noise (x1.08) where the saved photo removes 8%. It comes
  from the melanin step on dark pixels; at 40 it is +3%.
- The face area comes from three points. A strongly turned head or a hand on the cheek has not
  been measured; the phone run should include one. If it is off, option B is the next step.

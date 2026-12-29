# Head size and every face reshape: keep the detail the warp moves

Ledger: T3 (Dec 25 review, case POR-29).

## What the review said, and what the data shows

The self-test line for POR-29 reads "Head at 50 on 1 face(s): change 18.8 where it worked
(24.5% of the photo), background 0.00". The review took 24.5% as the warp reaching a quarter of
the photo. It is the area the tool changed, and the sample is a head-and-shoulders portrait in
which the head is about a quarter of the frame. The background changed 0.00 levels, so the lock
held. At 50 the head grows 4.5%, at 100 by 9%, scaled about the chin. The reach was right.

Checking it turned up a real defect. Next to the original, the head at 50 looked out of focus.

## Root cause

Every reshape tool (Slim, Head size, Volume, Eyes, Nose, the body tools) ends in
`BackgroundLock.warp`, which reads each moved pixel with a bilinear sample. A warp moves almost
every pixel by a fraction of a pixel, and a bilinear sample at a fraction averages its
neighbours. Measured against the exact answer on photo-like detail (a texture with a known
formula, moved by a known amount):

| Sample | quarter pixel | half pixel |
|---|---|---|
| Bilinear (old) | 23% off | 31% off |
| Catmull-Rom, clamped | 9% | 11% |
| Lanczos-3, clamped (new) | 5% | 6% |
| Lanczos-3, unclamped | 2% | 3%, but rings at edges |

On skin texture inside the head, after Head size, against the same skin scaled exactly:

| Head | old | new |
|---|---|---|
| 50 | 67% of the fine detail kept | 102% |
| 100 | 67% | 111% |
| -100 | 52% | 86% |

## Options

1. **Catmull-Rom bicubic, clamped.** 16 taps. Halves the error. Still visibly softer than the
   original on freckles and hair at 200%.
2. **Lanczos-3, clamped to the four nearest pixels (chosen).** 36 taps. Error about a fifth of
   bilinear. The clamp removes ringing at hard edges (hairline against sky, collar), at a small
   cost in accuracy. Weights depend only on the fraction, so they come from a 256-step table and
   are shared by the three channels.
3. **Supersample the warp.** Render at 2x and shrink. Twice the memory of the face crop and four
   times the work, and still limited by the sample used at 2x.

Option 2 wins: it is the standard for geometric resampling in Lightroom and phone galleries, it
fixes the cause in the one place every tool shares, and it adds no memory.

## Speed

The first version cost 15x bilinear. With the table and shared weights it was 2.4x. Rows are
independent (each writes its own pixels, reads a copy), so bands of 16 rows now run on all cores:
a 3 MP warp takes 147 ms on 4 cores against 217 ms for the old single-core bilinear.

## Slider

Kept linear: 50 is a 4.5% change and 100 is 9%, in the range Samsung's and Meitu's head tools
use. A curve would only make 50 harder to see.

## Tests

`WarpDetailTest`:
- a sub-pixel move stays within 10% of the exact image (old 23% and 31%);
- a hard edge moved by a fraction gets no halo and stays monotone;
- Head 50, 100 and -100 keep over 80% of the skin's fine detail against the exact scaled skin
  (old 67%, 67%, 52%).

Two fail on the old code; the halo check passes on both, as it guards the new sample.

Before/after: `gate-1.24.0/portrait/head-size_selftest-face_old-top_new-bottom_0-50-100_2x.png`.

## Revision after review (1.24.0)

**Exact where nothing moves.** A field with no move returns before touching a pixel, and a move
of whole pixels reads the source pixel itself (the weights are skipped when the fraction is under
1/10000), so both give the original back with a difference of 0. Tested.

**Not overshoot, not aliasing.** The 111% at Head 100 is above the exact answer, so I checked the
sample on its own:

| Check | Result |
|---|---|
| Sine grating 0.3 to 3.0 rad/px moved 1/4 and 1/2 px | gain at most 1.02 (Lanczos ripple at middle frequencies), 0.16 to 0.74 near the pixel limit |
| One-pixel checker moved (1/2, 1/2), (1/2, 0), (0, 1/2) | flat at 0.5, its true value there; no coarser false pattern |
| Zone plate scaled 9% up and down (Head size's range) with a 0.37/0.21 px offset | no value outside the plate's own range; under 6% off the exact plate |

Each kept frequency comes out at most 2% stronger, and the detail measure weights the middle
frequencies most, so a few points over 100% is that ripple. The clamp to the four nearest pixels
stops any value past its neighbours, which is why no edge or plate overshoots.

**Eye size and Liquify had the old blur.** Review asked whether every reshape tool uses the same
sample. Two did not: Eye size (`RetouchEngine.reshape`) and the Liquify brush each read with their
own bilinear sample, so the iris and lashes Eye size enlarges, and everything a brush pushes, went
soft while Head size stayed sharp. Both now use `BackgroundLock.Sharp`. Measured with the position
traced through the tool (red and green carry each pixel's own coordinates): Eye size 100 is 5.7%
off the exact image (was 21.7%), Liquify 5.5% (was 21.6%).

**Preview and saved photo.** The editor's preview runs the same `PhotoEditor.render` code on a
smaller copy, so every reshape tool's preview uses this sample. What differs is resolution: detail
finer than the preview's pixels can't show there. On a textured face, preview at half size against
the saved photo reduced to the same size, OKLab x100 on the skin:

| Tool at 100 | Mean | 95th percentile |
|---|---|---|
| Head size | 0.57 | 1.49 |
| Slim | 0.46 | 1.19 |
| Double chin | 0.39 | 1.16 |
| Face volume | 0.42 | 1.16 |
| Nose | 0.28 | 1.03 |
| Eye size | 0.06 | 0.41 |

All means are under 1.0; the 95th percentile is the texture finer than the preview grid. The
largest single values are on the outline that moves, where a half-size pixel straddles it.

**Time per tool**, JVM on 4 cores with a person mask (a phone has 8):

| Tool at 100 | 3 MP selfie (face crop 1200 px) | 12 MP selfie (face crop 2000 px) |
|---|---|---|
| Head size | 190 ms | 628 ms |
| Slim | 237 ms | 637 ms |
| Double chin | 282 ms | 782 ms |
| Face volume | 265 ms | 769 ms |
| Nose | 76 ms | 151 ms |
| Eye size | 24 ms | 44 ms |

The preview runs at the 3 MP column's size or less; the 12 MP column is the cost on save.

Tests added to `WarpDetailTest`: `noMoveAndWholePixelMovesAreExact`,
`noFrequencyIsBoostedAndNoneIsMadeUp`, `aZonePlateScaledLikeHeadSizeHasNoOvershoot`,
`eyeSizeKeepsTheIrisDetail` and `liquifyKeepsTheDetailItPushes`. The last two fail on the
previous commit (21.7% and 21.6% against a 10% bar).

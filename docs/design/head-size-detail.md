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

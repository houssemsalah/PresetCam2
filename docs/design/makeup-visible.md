# Makeup that shows at the default (ledger T2)

## Problem

Review of 1.23.24: "Makeup 1.2 average change: too weak at default". The face-crop average
hides where Makeup works, so it was measured where it acts, as OKLab distance x100 (about 2 is
the smallest step people see), on the portrait fixture with lips measured on the self-test
face (216, 179, 161) and a rosier lip (168, 96, 96):

| 1.23.27 | at 45 (default) | at 100 |
|---|---|---|
| natural lips | 2.3 | 5.0 |
| rosy lips | 1.2 | 2.6 |
| bright, well-lit lips (luma 0.80) | 0.6 | |
| blush peak | 0.8 | 1.7 |

So Makeup was at or below the visible threshold at the default and never "clearly made up"
at 100, which its own doc promised.

## Root cause

1. **Lips were pulled toward a target that is almost natural lip colour.** The shade was a
   Cb/Cr target (Rose Cr 0.135) and each pixel moved toward it by `0.75 x amount`. Natural
   lips already sit at Cr 0.08-0.10, so the move is a fraction of a small gap: about 6 RGB
   levels at 45 on natural lips, less on rosy ones.
2. **Bright lips were treated as teeth.** The teeth guard used a fixed luma window
   (0.72-0.88). On a well-lit face the lips themselves sit at 0.75-0.82 and lost half or more
   of the tint (0.6 at 45).
3. **Blush was capped below visibility:** at most Cr +0.032 at 100, a peak of 1.7.

## Options

1. **Raise the constants** (lip strength, blush Cr). Keeps the pull-toward-target model, so
   the result still depends on how far each lip happens to be from the shade: pale lips jump,
   rosy lips stay the same, and the fixed teeth window still fails on bright faces.
2. **Translucent colour layer in OKLab (chosen).** Each shade is a real lipstick colour in
   OKLab a/b with a depth (how much it darkens). Per pixel: a/b move toward the shade by the
   opacity, and lightness is scaled by `1 - opacity x (1 - depth)`. Scaling, never replacing,
   lightness keeps lip lines, highlights and the face's lighting; working in OKLab keeps the
   tint perceptually even across lip colours. Teeth and gloss are found **relative to this
   mouth's own lips** (median lip lightness from the lip core): teeth are brighter and nearly
   neutral, gloss is much brighter. Blush is an OKLab a/b shift on skin with a slight
   deepening, with an early-visible curve (`amount^0.75`) as brushed-on blush builds.
3. **Learned makeup transfer** (GAN-style). Best range of looks, but a model, a download and
   unpredictable identity changes for one slider; not justified here.

Option 2 gives every lip the same visible tint, fixes the bright-lip case at its cause and
stays cheap and deterministic.

## Results

| | 1.23.27 | now |
|---|---|---|
| natural lips 45 / 100 | 2.3 / 5.0 | 7.0 / 12.0 |
| rosy lips 45 / 100 | 1.2 / 2.6 | 4.1 / 7.0 |
| bright lips 45 | 0.6 | ≥ 5 |
| blush peak 45 / 100 | 0.8 / 1.7 | 2.5 / 4.6 |
| lip lightness texture (spread ratio) | kept | 0.8-1.25 |
| tooth edge and gloss inside the lip outline | kept | kept |

On the self-test face at 400% (gate-1.24.0/portrait): 45 reads as fresh lips and a light
flush, 100 as a clear rose lipstick and blush, with lip lines and skin texture intact and no
painted patch edges.

## Tests

`MakeupVisibleTest`: lip visibility at 45 and 100 for natural and rosy lips (with an upper bound
so it never becomes a mask), bright lips, texture, teeth and gloss, blush peak range, and
eyes, nose and background untouched. On 1.23.27 the three visibility checks fail (2.3, 0.6,
0.76); the guard checks pass on both, so the rewrite keeps what was right.
`PortraitExtrasTest`'s lip texture check now measures within each row, because the lip's soft
edge is a gradient, not texture.

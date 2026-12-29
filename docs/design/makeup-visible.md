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

## Revision after review (supervisor, Dec 29)

The supervisor asked for four things: Makeup never on until chosen; one shade that suits fair,
mid and deep lips (lightness order kept, no clipping, no hue flip); blush and lip edge that hold
on a turned head and an open mouth (lip edge 1.5 px or less, no colour outside the outline);
and an upper bound of about 14 at 100.

### Never on by default

Makeup is only an editor step. EditState and EditHistory start empty, 45 is only where the
slider starts once the step is added, RetouchSettings has no makeup field, and one-tap retouch
adds no lip colour (`makeupIsNeverOnUntilChosen`: lip chroma 0.087 -> 0.081; the small L lift
is teeth whitening).

### Lip colour by lip depth, in gamut

Options: (a) one target for every lip (old: Rose on a deep lip went to rgb 128,24,50, neon,
and Berry clipped green below 0); (b) a target per skin type, picked from the face; (c) the
shade's chroma scaled by this lip's own lightness, `(L / 0.58)` kept in 0.72-1, as a
translucent colour reads on a deeper lip, then chroma reduced at the same L and hue until the
colour fits sRGB. (c) wins: it needs no skin classification, works between types, and the
gamut search keeps the hue where a channel clip would shift it.

| Rose | fair L 0.69 | mid L 0.58 | deep L 0.44 |
|---|---|---|---|
| saturation (C/L) at 100, old | | 0.258 | 0.336 |
| saturation at 100, new | 0.222 | 0.265 | 0.265 |
| moved at 45 / 100, new | 5.2 / 8.9 | 4.6 / 7.8 | 3.4 / 5.8 |

Lightness order is kept, hue stays within 12 degrees of the shade for all shades, and no shade
passes 14 at 100 on five lips.

### Lip edge

Options: (a) the old outline with a 0.035 x lip-width blur: soft, but it bleeds the colour
2-5 px onto skin and hides nothing when the outline is off; (b) grow the mask from the image
(lip-like pixels) beyond the outline: follows real lips on clean tests, but on the gate faces
it coloured lip-coloured skin below the lip in hard patches; (c) the outline drawn with
supersampled (4x4) edges, nothing outside it, and the image only holding pixels back: near the
outlines a pixel takes the colour by how lip-like it is (between the skin just outside and the
lip's own median colour), deep inside the band the whole lip takes it (creases and highlights
too), and lip-coloured pixels may carry it on just past the outline (1.2% of the lip width,
2 px on a 160 px mouth) so a soft real edge stays soft. (c) wins.

What was tried and dropped: letting the colour cross the inner outline further into the mouth.
On the gate faces blurred tooth edges and gums read as lip-coloured and took a pink rim.

Teeth (brighter, near neutral), gloss (much brighter) and a dark open mouth (0.25 below the
lip) are kept by their own guards. When lip and skin differ too little to judge (a nude lip),
the outline alone draws the edge.

Measured (`theEdgeFollowsTheLipNotTheOutline`, outline true, 2.5 px too wide, 2.5 px too
narrow): skin 2 px or more outside the lip moves 0.0 in all three; the lip's edge row takes
92-93% of the core; the edge goes from 90% to 10% within one pixel. Open mouth with the inner
outline 2.5 px too far in: dark gap 0.003, teeth 0.002 (lips 7.8).

### Blush on a turned head

Options: (a) the old symmetric placement at fixed shares of the face box: at 45 degrees the far
blush sat at the face edge; (b) a 3D head pose from the landmarks: needs a pose solver for a
cosmetic; (c) each cheek placed on its own half: between the mouth's centre and that side's
outline at blush height, 20% of the way from the eye toward the edge, kept in 30-70% of that
half, sized and feathered by that half's width. (c) wins.

At 30 and 45 degrees (ellipsoid head 95 px deep, silhouette outline): nothing outside the face
(0.05), nothing on the ear, each blush on its own cheek, the far one not at the edge, far peak
5.7 / 6.4 against near 5.0 / 5.1.

### Tests and gate

`MakeupFitTest` (7 tests) fails 3 on the old code (deep saturation, far blush at the edge,
colour past the lip) and passes on the new; `MakeupVisibleTest` and `PortraitExtrasTest` pass.
Before/after on the gate face at three skin depths (original, old 45, new 45, old 100, new 100,
lips at 3x): `gate-1.24.0/portrait/T2-makeup-{sample,deeper,paler}-old-vs-new.jpg`. The staged
self-test face draws its lips as straight lines (a box), which cannot judge an edge, so these
sheets use a lip outline traced on the sample with ML Kit's point counts. On the deeper sheet a
small step at the lower lip's right inner corner is that traced outline cutting the lip, not
the colour.

Time on a 740 x 824 face: 110-290 ms on the desktop JVM for the whole Makeup step.

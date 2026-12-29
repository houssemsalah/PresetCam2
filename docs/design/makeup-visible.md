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

## Lip edge, second round (image-quality review, Dec 29)

The image-quality review measured the layer's lip edge at 2.7 px against the photo's 4.3 px and
asked for the colour's edge to match the photo's own local lip edge, centred on it, with no hard
line on the upper lip.

### Root cause, measured

On the gate faces at Rose 100 the old code's colour edge was 1.4-1.5 px (10-90%) on every edge,
against the photo's own 6.5 px (upper lip) and 8-12 px (lower lip). Each step was measured on a
soft test lip (`theColourEdgeIsAsSoftAsThePhotosOwnLipEdge`):

1. A smoothstep on lip-likeness halved the edge's ramp.
2. The outline's cover multiplied the matte inside the lip, so the inner half of a soft edge got
   full colour at the outline.
3. The colour was let past the outline by only 1-2 px, which cut the edge's outer tail.
4. Each pixel was pulled to the shade, so the paler (more skin-like) edge pixels moved further than
   the lip and the edge read harder than its matte.
5. One lip colour for both lips: the upper lip of the gate face reads 1.2-1.4 against the median
   (which the lower lip sets), so, clipped at 1, it took full colour 2 px before the photo's lip
   did. That is the hard upper-lip line.
6. Lightness in the matte: the shadow under the lower lip is darker skin, and it read as part lip,
   carrying the colour about 3 px onto the chin.
7. A noise floor taken as a percentile of the skin sample also counted the soft edge's tail and
   any shading there (0.1 on the soft test lip) and cut the tail off.

### Options

(a) Blur the matte to the photo's measured edge width: one width for the whole mouth, and it
blurs a hard edge as much as a soft one. (b) A learned lip matte: no model on the device for this
and it would need its own tuning. (c) The photo's own blend as the matte: on a soft edge a pixel is
part lip and part skin, so its share of the way from the skin's colour to the lip's is its matte,
taken linearly, with nothing that steepens it. (c) wins, with these parts:

- The share in a/L and b/L (scaled to the skin's L) instead of a and b: OKLab is a cube root of
  light, so shade scales L, a and b alike and leaves the ratios alone. The shadow under the lip
  reads as skin. Lightness counts only for a nude lip whose hue is close to the skin's.
- Each lip against its own level: the median share of the upper lip and of the lower lip (split
  midway between the inner outlines), softened so they meet at the corners, never under 0.6.
- A 3x3 median of the share (sensor noise without widening the edge; a 3x3 mean widened a hard
  edge by a pixel each side).
- The skin's noise floor from the grain alone (the robust spread of each pixel less its 3x3
  median, three of them), and the matte faded in from zero to twice the floor, not shifted.
- Past the outline as far as half the photo's measured edge width plus the outline's error
  (2 px), never into the mouth.
- One colour offset per mouth (lip median to shade) scaled by the matte, so the colour's edge is
  the matte's.

Tried and dropped:

- The share in linear light (projection): skin shadows read as lip (skin max 0.80).
- Each lip's level as a local maximum: the gloss highlight and, across the mouth, the redder upper
  lip set it and took a quarter of the colour off the lower lip (ΔE 7.6 against 9.1).
- Unmixing each pixel in linear light as u x lip + v x skin: exact on a test blend and shade-proof
  in theory, but on the gate faces it tinted the chin (ΔE 0.25-0.44), moved the lower edge 2.9 px
  out and dropped the test lip to 85% with its centre 0.4 px off.
- Taking the lip colour from the more lip-like half of the core: amplified the lip's texture to
  1.56 (bar 1.3).

### Results

Soft test lip (blended in linear light, matte radius 1 and 2, outline true and 1.5 px off either
way), colour 10-90 width against the photo's:

| | old (cb7a8d3) | new |
|---|---|---|
| radius 1, photo 3.23 px | 0.76-1.03 px | 3.10-3.13 px |
| radius 2, photo 5.35 px | 0.74-1.51 px | 4.39-4.92 px |
| centre against the photo's | -0.81 to +0.41 px | -0.21 to +0.05 px |

Gate faces at Rose 100 (traced outline, columns across the middle of the mouth), photo edge by
OKLab a:

| face, edge | photo | old | new | new centre |
|---|---|---|---|---|
| sample, upper | 6.45 px | 1.52 px | 6.54 px | +0.40 px |
| sample, lower | 12.48 px | 1.48 px | 5.15 px | +1.51 px |
| paler, upper | 6.57 px | 1.43 px | 4.12 px | -0.14 px |
| paler, lower | 7.94 px | 1.50 px | 5.36 px | +1.19 px |

The lower lip of the sample fades into the chin's own redness over 12 px; the colour follows the
lip's part of that. The paler face's upper edge is the narrowest left: in a/L and b/L its own edge
is about 5 px (its a profile is wider because the lip also darkens), and the colour is 4.1 px.

Colour on the lips is kept: lower and upper lip core ΔE at Rose 100 is 8.7 / 10.1 (old 9.1 /
10.0) on the sample and 8.1 / 10.1 (old 7.8 / 10.1) on the paler face. Skin just below the lip
moves 0.01 and just above it 0.04-0.26.

The deeper gate face is a fixture artefact for this measure: the deepened skin fades back to the
original paler, pinker tone next to the lips (column x 320: 194/143/92 going to 215/170/135
toward the lip), so that band reads as part lip, on the old code too (centres +4.0/+4.7 px).

Time for the whole Makeup step on the 740 x 824 face: median 91 ms (old 75 ms), desktop JVM.

Sheets: `gate-1.24.0/portrait/t2_lipedge_{t4,t4pale,t4deep}_3x.jpg` (photo, cb7a8d3 Rose 100,
new 45, new 100) and `..._{upper,lower}_8x.jpg` (photo, old, new).

Still to check: real ML Kit outlines from the next phone zip (the zip's Makeup case keeps only a
324 x 160 picture and no outline).

### Test

`theColourEdgeIsAsSoftAsThePhotosOwnLipEdge`: a soft lip (drawn lips blurred twice, radius 1 and
2, blended with the bare face in linear light), outline true and 1.5 px too wide and too narrow;
the colour's 10-90 width must be 0.8-1.25x the photo's and its centre within 0.75 px. It fails on
cb7a8d3 (0.74-1.51 px against 3.2-5.4 px) and passes on the new code. `MakeupFitTest` (8),
`MakeupVisibleTest` (6) and `PortraitExtrasTest` (12) pass; the full suite runs 1681 tests with
only the 7 known fixture failures.

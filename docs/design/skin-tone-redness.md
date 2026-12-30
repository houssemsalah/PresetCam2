# Skin tone, Redness and Smooth: the skin under the flaw

Version 1.23.26. Reported: "Spots tone skin dont work", "All the other skin beaty configs also dont
work properly". The 1.23.24 self-test passed them on a one-pixel change.

## Measured problem (strict self-test, staged sample face, default settings)

| Tool | Planted flaw | Removed before the fix |
|---|---|---|
| Skin tone, Auto and painted | brown blotch, 7 mm, -9 levels of brightness, a little warmer | 5-8% |
| Redness, Auto | red patch on each cheek, +11 Cr | 11% left, 55% right |
| Redness, painted | same | 2% and 18% |
| Smooth | blotchy skin | 15-28% (the planted blotches were spot-sized; see below) |

Each case is judged against the same tool on the clean face, so evening the face's own skin is not
counted against the tool, and only the planted flaw is.

## Root causes

1. **The reference included the flaw.** Redness compared each pixel with a wide blur of the skin
   (radius a sixth of the face), most of it the face's average. A red patch on a cheek that is
   naturally a little less red than the face average sat under the dead band and stayed.
2. **Painted mode used only the painted pixels as reference.** Paint a red patch and the
   "surrounding skin" was the patch itself, so nothing changed (same fault fixed for Under-eye).
   Widening the paint alone was not enough: on the sample face the widened paint over the
   forehead reached the fringe, and golden hair became "the skin around", so the forehead
   blotch moved toward hair colour and only 32-39% of it went.
3. **Skin tone kept a dark blotch's brightness** (luma treated as face shape), and later versions
   judged blotches with gates (only darker pixels, only browner pixels) that failed on real
   skin: the cheek and forehead blotches sit on highlights, and the face's own colour drift
   (plus or minus 0.1 to 0.25 in melanin share) is larger than a blotch (0.02 to 0.08).
4. **The test planted flaws by adding RGB**, which clips on highlights and is not how pigment
   looks; and it scored removal in RGB, where brightness swamps colour.

## Physics used

Skin colour in ln(RGB): a change of light or shape moves all three channels equally; pigment
moves them along its absorption vector (melanin (-0.30, -0.52, -1), haemoglobin (-0.06, -1,
-0.78)); shine adds white light. Haemoglobin is well separated from shine and shading, so Redness
can solve for it per pixel. Melanin's colour direction is almost the reverse of shine's, so a
per-pixel melanin/shine split is ill-conditioned (determinant 0.01-0.04); three tried forms of it
(three-basis solve, dichromatic diffuse split, linear three-unknown solve) all absorbed the
blotch into "less shine" and removed 2-7%.

## Design

`SkinPigment` (retouch): ln-RGB planes, the robust local baseline and the pigment removal.

- `typicalAround(low, weight, radius)`: a skin-weighted blur, then two reweighting passes where
  each pixel's vote falls as 1/(1+z^2) with its distance from the estimate (z = summed ln
  difference / 0.06). The blotch, highlights and shadows stop voting, so the baseline is the
  typical skin around them.
- `colourShare(d, pigment)`: how much of a ln-RGB difference lies along the pigment's colour,
  with the equal (light/shape) part removed.
- `remove(image, mask, amount, pigment)`: multiplies the pixel by exp(amount * pigment), which
  gives back both the colour and the light the pigment absorbed.

**Skin tone**: each skin pixel, softened over 2 px, is compared with `typicalAround` at a sixth of
the face. The melanin share of that difference is taken out linearly: share x min(1, 2 x slider),
held back softly past 0.25 (a mole or a brow is not a blotch). Linear means a blotch on a
highlight or in shade loses the same part as one on matte skin, and paler patches come up toward
the skin around them the same way; no gate decides what counts. Fine chroma noise and, above 50,
zone evening follow in YCbCr as before.

**Redness**: per pixel, the haemoglobin excess over a field a quarter of the face wide (local)
and over the face (broad) is solved together with light and shine; the local excess is taken out
by min(1, 1.8 x slider), the broad rosy zones by a smaller share that grows with the slider.

**Smooth**: frequency separation in brightness. Pores (finer than face/220) and the skin's fine
grain (up to twice that) stay, softened only by Texture. The blotchy middle band is measured in
ln(brightness) against `typicalAround` within 2.7-5.2% of the face (widening with the slider) and
taken out linearly, min(1, 1.8 x slider). Measured on the sample face before choosing:

- At a blotch's scale most of the variation on a real face is its shape (the nose, the
  nasolabial folds, the cheekbone's light and shade): the natural deviation from a blur at that
  scale has a median of 0.058 ln, more than a planted blotch (0.044). Any rule that judges by
  size of the deviation (a dead band, a limit, a coherence gate) either keeps the blotches or
  flattens the face.
- An edge-aware base (the old guided filter, or a bilateral grid) keeps a blotch on a slope as
  part of the slope: 55-65% of each blotch stayed. A plain blur averages the blotch into its own
  base. The robust average (`typicalAround`) does neither.

So the evening happens only where there is open skin to even: `RetouchEngine.openSkin` places soft
ellipses on the two cheeks, the forehead and the chin from the eyes, mouth and face axis (a box
from the face rectangle when there are no contours). The nose, the folds, the jaw line and the
eye sockets keep their light and shade. Painted mode evens what was painted.

An evened patch also takes the colour of the skin around it (fully once its light changes about
8%): taking the light out of a shine spot and keeping its pale colour left a grey spot, seen on
the first visual check.

**Speed**: `typicalAround` works on a grid eight cells per radius (the baseline is smooth at that
scale) and shares one weight blur across its planes. On a 737 px face crop (1253 x 1601, test
machine, warm): Smooth 160 ms in 1.23.25, 345 ms first version, 205 ms now; Skin tone 200, 310,
250 ms. Results within one percentage point of the full-resolution baseline.

**Painted mode**: the tool changes only the painted skin. Its reference is the skin around the
paint, the paint widened by a sixth of the face, times skin likelihood, times likeness in colour
to the painted skin (gaussian in ln-RGB with width 1 around the painted skin's median). Hair,
brows and lips near the paint no longer set the reference.

## Test (self-test BeautyCases, unit test BeautyCasesTest)

- Flaws are planted physically: in linear light, on the diffuse part of the skin only (the
  shine stays), as melanin (Skin tone), haemoglobin (Redness) or yellow (Teeth).
- Removal is scored in CIELAB, energy-weighted per area, against the same tool on the clean face,
  so evening the face's own skin is not counted for or against the tool.
- Removed share of each planted flaw: fail under 40%, warn under 55%. An area whose flaw is under
  3 levels does not count on its own.
- Lips and eyes may change by at most 2.5 levels (warn) / 5 (fail); background likewise.
- The whole face's colour outside the blotches may not shift by more than 4 levels (warn) / 8 (fail).
- Smooth: blotches are planted as soft patches 5% of the face wide, three lighter and three
  darker (the first version planted mostly lighter ones, which is a brighter zone, not
  blotchiness). It must keep at least 55% of pore detail (warn), 35% (fail), and the face's own
  shape (its light and shade at 1/14 of the face, on the clean face) may change by at most 1.5
  levels (warn) / 3 (fail), so a tool that flattens the face to pass cannot.
- A renderer that does nothing, or a tenth of the real effect, must fail.
- Visual: the clean / flawed / after tiles at full size, and the tool on the clean face, are
  looked at for flattened shape, halos, colour casts and grey skin before a change counts as fixed.

## Result (sample face, 369 px wide, default settings)

| Tool | Auto | Painted |
|---|---|---|
| Skin tone | 57-82% of each blotch gone, no face colour shift | 56-81% |
| Redness | 79-82% | 67-69% |
| Smooth | 68-82% of the blotchiness gone, pores kept 72%, face shape change 1.32 levels | 60-81%, pores 81%, shape 0.41 |
| Whiten | 76% of the yellow gone, lips 0.5, skin around the mouth 0.0 levels | 76% |
| Eyes | detail +26% | +27% |

Smooth before: 22-32% with the same balanced blotches. Tried and dropped: a wider guided base,
a bilateral base (10-29%), a redescending limit (negative), coherence gating (-1 to 28%), a plain
wide blur over the whole face (34-63% but face shape change 4.2-7.2, nose and folds flattened
when looked at), half-keeping strong light patches (planted blotches on a cheek highlight then
stayed: 39-68%).

Seen by eye: blotches gone, face colour unchanged, no halo, no grey spots; Smooth keeps pores and
the nose and folds, and tones down the cheek's hot spot where a light blotch sat on it.

## Teeth (Whiten)

Measured (1.23.25): 43% of the yellow gone in auto; painted, the brush greyed the skin above the
upper lip (14,939 skin pixels whitened, seen as a grey band).

Root causes: the tooth gate was too strict on yellow (stained teeth fell out of it), and teeth
cannot be told from skin by colour alone: "red across yellow" (0.94 cr + 0.35 cb) is 0.035 on
teeth and 0.047 on the skin inside a careless stroke, with ranges that overlap.

Design:
- Whitening drains the yellow (cb) and some red (cr) in proportion to strength, and lifts luma a
  little with a y(1-y) curve so bright teeth never clip.
- The gate keeps bright, low-chroma pixels and drops clearly red ones (lips, gums).
- Painted Whiten is cut to the mouth opening (between the lips, widened 3% of the mouth's width)
  when the face outline is known, the same opening auto uses. Without an outline the brush is
  used as painted.

Test: removed yellow (warn under 55%), lips at most 2.5 levels, a new check on the skin around
the mouth (a ring 1.4 x 2.2 times the lips, lips excluded) at most 2.5 levels, teeth brightness
change under 15 levels.

Result: 76% of the yellow gone in auto and painted; lips 0.5 levels; skin around the mouth 0.0;
teeth +3.2 levels. Seen by eye: teeth white without going blue or grey, lips and skin unchanged.

## Eyes

Measured (1.23.25): eye detail +10% at the default 40, barely visible by eye.

Design: the eye opening's detail (at 1/16 of the eye's width) is raised more (clarity 1.3) with a
wider soft limit (0.08), so the iris texture and lashes read; whites take only a tenth of that, so
no glowing halo appears beside a dark iris; darks take less in proportion to their luma, so the
iris edge and pupil are not crushed. The iris lifts a little (only pixels darker than skin, so the
lids stay), whites lift a little and lose their colour cast.

Result: +26% detail at the default, +77% at 100. Unit test: a hard white/iris edge at 100 never
glows over 0.83 or crushes under 0.065. Seen by eye: crisper eyes, no halo.

## One-tap and camera retouch

That path has no Redness control, so its Even tone also runs Redness at the same strength (the
editor keeps them separate tools). Unit test: Even tone at 100 calms a red blotch while keeping
the light on the face.

## Checked on a real selfie (Dec 28, Houssem's own photo from the Dec 25 run)

The staged sample face is front-on, evenly lit and has no shine. A real selfie taken with the phone held low
(face tilted up, strong shine on the nose) showed three faults the sample hid:

| Fault | Cause | Fix | Check |
|---|---|---|---|
| Smooth dulled the shine on the nose (18 levels darker) and lifted the shade between the brows | The forehead area of `openSkin` was placed by eye-to-mouth distance; tilted up, it landed on the brows and the top of the nose | Forehead placed from the brow contours, starting just above them; nose ridge and each eye with its under-eye are kept out | Nose shine now within 2 levels; `smoothKeepsTheNoseAndEyesButOpensForeheadAndCheeks` |
| Smooth barely softened forehead lines | The forehead area covered only a thin band (0.28 of eye-to-mouth) above the brows | Area runs 0.06 to 0.70 of eye-to-mouth above the brows; the skin mask stops it at the hairline | Lines visibly softer at 55, more at 100, brows keep their edge (gate tile) |
| Skin tone at 100 tinted the nose shine green-yellow | Shine is paler, so it reads as missing melanin; where red is clipped its real value is unknown, and adding melanin lowered it | A paler patch is not evened as its brightest channel nears clipping (0.985 to 1); darker patches, whose colour is measured, are evened as before | Shine keeps its colour within 0.01; `evenToneLeavesTheShineItsOwnColour` (fails on the old code) |

Face colour after Redness 100 and Skin tone 100 on the same photo: forehead, cheeks and nose within 1.5 levels of
luma and 1.1 of chroma, so neither adds a cast to skin that has no flaw. Smooth auto after these changes: blotchiness
66 to 75% gone, pores kept 73% (sample face). Gate tiles: /mnt/project-files/presetcam/gate-1.23.26/ (personal photo, not in the repo).

At Smooth 100 the nose shine is softened but kept; at 100 the whole face is strongly smoothed by design.

## 1.23.27: the nose shine (second review, blocker 2)
At 100, Skin tone speckled the shine on his nose: fine detail on the tip went from 2.14 (before)
to 2.54. The guard that fades the correction near clipping read each pixel's raw colour, so pores
in the shine flickered between "near clip" and "not". It now reads the softened colour (the same
2 px softening the blotch measure uses), so the fade is smooth across the highlight. Nose fine
detail at 100: 2.13 (the original's level). SkinToneKeepsShineTest fails on 1.23.26.
Gate image: gate-1.23.27/nose-before-old100-new50-new100.png.

## Light hair inside the outline (review of 1.23.26, T4c)

**What he saw.** Skin tone pulled a light blonde fringe toward skin colour: the strands over the
forehead turned pink-beige where they met the brows.

**Root cause, from the mask.** `RetouchEngine.skinMask` tells hair from skin by two cues only:
darker than the face's own skin (`HAIR_DARK_*`) and rough at pore scale (`HAIR_ROUGH_*`). A blonde
or grey fringe is as bright as skin and its strands blur smooth at that scale, so it passes both.
Measured on the repository's sample face with its brown hair recoloured (hair found by colour,
same strand shading kept), mean mask on the hair inside the outline before the fix:

| Face | Mean mask on hair (whole lock) | Hair pixels with mask > 0.5 |
|---|---|---|
| brown (sample) | 0.41 | 5189 |
| pale skin, brown hair | 0.40 | 4733 |
| blonde | 0.61 | 10787 |
| platinum | 0.55 | 8878 |
| deeper skin | 0.60 | 10497 |

Tone then evens whatever the mask covers toward the face's typical skin, so the fringe took on
skin colour (8.3 levels mean move on blonde hair, the same as on skin).

**The cue that separates them.** Hair has no blood under it. In ln(R, G, B), relative to this
face's own typical skin (median over mask > 0.5), each pixel splits into light (1, 1, 1),
melanin and haemoglobin (`SkinPigment`). Skin, including a pale forehead, freckles and a
specular shine, stays within its own spread on the haemoglobin axis; blonde hair sits at
-0.11 (p50) against skin's p1 of -0.05, and the face's robust sigma is about 0.03.

**Options.**
1. Hue gate (hair is yellower than skin). Rejected: skin's hue p95 (72.9 in OKLab) overlaps hair's
   p5 (69.7) on the sample, and a warm light moves skin hue across it.
2. Haemoglobin deficit on the basis light + shine (1/colour) + haemoglobin. Rejected: it reads a
   shine as part of the deficit and cost 2 to 4% of skin weight.
3. **Chosen: haemoglobin deficit on light + melanin + haemoglobin, cut only where a lock reaches
   the outline above the mouth.** Deficits beyond 2.5 robust sigmas start a lock at the outline's
   edge (soft geometry under 0.9); the cut follows it through pixels beyond 1.25 sigmas and grows
   to full at 2.5 (smoothstep). Two guards: a patch with no blood in the middle of the face
   (concealer, a yellow light, a scar) never touches the edge and stays; and no lock starts below
   the mouth, because at the jaw the outline meets the neck, whose skin carries less blood than
   the cheeks (without this guard the neck lost up to 0.53 of its mask). Sigma has a floor of
   0.015 so a very even face is not cut by its own noise.

**Result** (mask, same faces; skin is everything more than 7 px from the hair, dark clothing left out):

| Face | Hair core kept | Whole lock kept | Skin weight lost | Largest drop on skin |
|---|---|---|---|---|
| brown | 32% | 54% | 0.03% | 0.00 |
| pale | 27% | 50% | 0.01% | 0.12 |
| blonde | 1% | 7% | 0.10% | 0.20 |
| platinum | 3% | 14% | 0.02% | 0.08 |
| deeper | 41% | 58% | 0.01% | 0.03 |
| forehead and nose shine | 33% | 56% | 0.01% | 0.00 (shine zone mask 0.852 before and after) |

Tone 100 on the fringe (mean move on the hair inside the old mask): blonde 8.34 to 0.93 levels,
platinum 7.39 to 1.22, brown 6.02 to 3.60; skin moves the same as before (7.7 to 8.0 levels).
The live preview (`SkinField`) builds the same mask, so it follows.

**Cost.** The cut runs on the outline's box only, on a grid a third of the blur's radius apart,
with medians from at most 16 384 skin samples: the whole skin mask on the 740 x 824 staged face
goes from 27 to 42 ms (best of 8 runs on the build machine); before the box and grid it was +58 ms.

**Test.** `LightHairMaskTest`: on the sample face recoloured blonde and platinum the mask on the
hair core inside the outline must stay under 0.08 (old code 0.78; now 0.03 and 0.02) and skin may
lose at most 0.3% more than recolouring alone costs; a bloodless patch on the cheek must keep 99%
of its mask (it keeps 100%; with the edge rule removed it fell to 0.91, so the test guards it).

**Sheets.** `gate-1.24.0/portrait/light_hair_tone_{blonde,platinum,brown}.jpg` (original, Tone 100
before, Tone 100 after) and `light_hair_masks.jpg` (face, old mask, new mask). The faces are the
repository's sample with recoloured hair; no photo of his with light hair was available.

### Every hair colour (image reviewer's CHANGES on 902c7da, Dec 29)

The blood test alone missed hair that holds melanin. Measured against the sample's skin in robust
sigmas (light, melanin, haemoglobin): light brown +4.2 melanin and +0.4 blood, ginger +10.5 and
+3.9, auburn +7.3 and +12.5, strawberry blonde +3.1 and +2.8. Red pigment (pheomelanin) projects
onto both melanin and haemoglobin, so ginger "has blood"; the sample's own light-brown fringe kept
0.30 of its core in the mask (Tone 100 moved it 4.2 levels).

Options:
1. **A hue gate for red hair.** Rejected: ginger and auburn hues overlap flushed and tanned skin.
2. **Distance from skin in any direction (blood and melanin, both ways).** Rejected: blood excess
   is a flushed cheek, and the cut took 6.5% of the skin.
3. **Chosen: hair is short of blood or holds more melanin than this face's skin**, each measured
   against the skin's own line through lightness. Melanin alone took the sample's shadowed far
   cheek (shadowed skin reads 3 sigmas warmer at 5 sigmas less light: 23% of that cheek's weight);
   fitting melanin and blood on lightness over the face's own skin (least squares, refitted
   without 3-sigma outliers) puts that cheek at 0.1 sigma, while hair stays 4 to 15 sigmas out.

| Hair (test face) | Core in mask before the cut | 902c7da | Now | Tone 100 core move now |
|---|---|---|---|---|
| Brown (the sample's own) | 0.300 | 0.112 | 0.042 | 0.59 levels |
| Light brown recolour | 0.800 | 0.791 | 0.004 | 0.07 |
| Strawberry blonde | 0.817 | 0.814 | 0.002 | 0.04 |
| Ginger | 0.647 | 0.646 | 0.000 | 0.01 |
| Auburn | 0.158 | 0.158 | 0.000 | 0.01 |
| Blonde | 0.776 | 0.032 | 0.000 | 0.01 |
| Platinum | 0.580 | 0.021 | 0.012 | 0.17 |

Skin: the sample's shadowed cheek keeps its weight (3594 before the cut, 3594 now; 3351 without
the lightness line); the bloodless cheek patch is still kept (1.0004); skin more than 30 px from
the hair moves 0.01-0.10%. The hairline is the next section.

Check: LightHairMaskTest covers brown, light brown, blonde, platinum, ginger, auburn and
strawberry blonde (core < 0.1, Tone 100 move <= 2 levels, far skin floors per face), the
forehead below the fringe (next section) and the sample's shadowed cheek; the old code fails the
first, the melanin cut without the lightness line fails the skin floors and the cheek. Sheet:
gate-1.24.0/portrait/light_hair_tone_all_colours.jpg (photo, Tone 100 before and now, both masks).
Still for the phone zip: one real light or red-haired face, since these are hard-edged recolours.

### The hairline, and what the cut changed elsewhere (round 2, Dec 30)

**The cut ended inside the forehead.** It was made on a grid (the colour blur is faceWidth / 60)
and multiplied into the mask before the mask's feather (two box blurs of faceWidth x 0.015), so
the cut faded 10 to 20 px into the skin below a fringe: on the forehead strip below the sample's
fringe, the row next to it lost 4%, rows 95-99.5% as bright as the lit skin lost 1-4%. My own
skin floors had compared each face with the new code's brown face, so they hid it.

Options:
1. **Grow the kept side by the feather's reach before feathering.** Rejected: on the sample the
   fringe is thin, so the hair's core went back into the mask (0.20-0.48) to keep the skin.
2. **A narrower feather for the whole mask.** Rejected: the feather is what keeps Smooth and Tone
   from leaving edges at the eyes, brows and lips; it is not the cut's to change.
3. **Chosen: the cut is applied after the feather, with its own narrow edge, and ends where each
   pixel's own colour says the hair ends.** The grid still decides which locks are hair (joined
   to the outline's edge, fuzzy connectedness); its reach is widened by one cell and, inside it,
   every pixel is judged against the same skin lines at a blur of one grid cell, in sigmas of the
   skin's spread at that scale. The kept plane gets a soft edge of a third of the feather.

| Forehead below the fringe, mean mask on rows at least 95% as bright as its lit skin | Before the cut | Cut before the feather | Now |
|---|---|---|---|
| All seven faces | 0.7904 | 0.7783-0.7873 (-0.4 to -1.5%) | 0.7893-0.7904 (0.00 to -0.14%) |

Row by row on the sample, the loss now stops where the photo reaches 95% of the forehead's
brightness (the fringe's own soft edge above that is cut, as it should be). The fringe's core
leaves the mask more cleanly too (table above). Test: foreheadBesideTheFringeKeepsItsWeight, floor
0.3% under the pre-cut value; the cut-before-feather code fails it on every face.

**Fuzzy connectedness instead of a flood.** A hard flood flipped a whole lock in or out when one
weak pixel on its bridge crossed the line, so the cut jumped as the face moved by a pixel. Now a
pixel's reach is the weakest link on its best path from a seed (max-min propagation by
alternating raster sweeps, the same result whatever the order).

**A face at the frame's edge.** SkinFieldTest moves a face by a few pixels near the frame's edge
and wants the same field: the gap was 0.00079 before this work and 0.0011 after round 2's first
pass. The cause was older than the cut: SkinField.measure clipped its crop at the frame's edge,
which shifted the evenTone grids under it. Its crop now follows the face past the edge and reads
the edge's own pixels there (gap 1.6e-9); the cut's grid is anchored to the face the same way.

**The acne spot beside the nose.** AcneRealFaceTest failed on round 2's first pass: with the
fringe out of the skin mask, spot 2 (beside the nose's shadow) measured radius 6.0 instead of
7.3, and its own darkening fit landed 31% off the face's, just inside the 35% line where the
healer switched to its own fit, so it healed 10 levels too bright. The switch is now a blend
(own fit fully trusted within 15% of the face's, the face's beyond 35%, smooth between): spot 2
heals 59% (61% with the old mask), the others are unchanged; SkinHealerTest passes.

**Redness Auto on the self-test face.** With the cut made before the feather, the whole face's
colour shift read 4.10 levels (warning line 4.0; 3.94 before the cut): the cut's fade had taken
the forehead under the fringe out of the skin the tool compares with. With the cut after the
feather it reads 3.97, under the line, which stays at 4.0.

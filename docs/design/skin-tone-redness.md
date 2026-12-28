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

# Contour stays on skin

Version 1.23.27. Second review of 1.23.26, blocker 1.

## Measured problem
On his portrait (face19), Contour at 100 painted a grey band on the wall beside his cheek: about
27,000 pixels moved by more than 3 levels, up to 22, with a hard edge. The shade mask came from
the face outline alone, feathered over a tenth of the face, and the outline reaches past the
cheek and jaw onto whatever is beside them. The self-test passed it because it only measured the
change inside the face.

## Fix
- The shade and light are multiplied by the skin mask Smooth uses (outline times skin colour,
  hair and beard cut out).
- Three gates read at pore scale (a box blur of 1/120 of the face width) stop the feathered skin
  mask a few pixels past the cheek: skin likelihood of the local colour, a darkness floor against
  the face's own median skin luma (hair beside the cheek has skin's hue but is much darker), and
  a warmth floor against the face's median warmth (a warm grey wall passes the broad skin test).
- Skin's own edge is a real edge in the photo, so stopping there leaves no new line.

## Check that catches it
ToolCases.besideFaceMovedPct: the share of non-skin pixels in a band around the face box that
moved by more than 3 levels; the band reaches a quarter of the face box past it. A skin-only tool
(Smooth, Acne, Skin tone, Redness, Contour) fails above 1%. ToolCasesTest.aSkinToolThatDarkensBesideTheFaceFails and
ContourStaysOnSkinTest both fail on 1.23.26.

## Proof
face19 at 100: wall pixels moved by more than 3 levels, 26,960 before, 1 now; the cheek's shade
is unchanged in strength. Gate images: gate-1.23.27/contour-before-old100-new100-diffs.png and
contour-cheek-wall-zoom.png.

## Limits
A wall or fabric of exactly skin's colour and brightness right next to the cheek can still take
some shade. The beside-face check would flag it.

## 1.23.28: Contour rebuilt (design note, before code)

**Faults (supervisor, 1.23.27 review; rated a medium fix).**
1. The darkness gate (`luma ≥ 0.55 × median skin luma`) switches Contour off on the shadow cheek of a
   side-lit face, the face where contour matters most.
2. The warmth gate (`warmth ≥ 0.35 × median warmth`) fails under mixed light (window on one cheek,
   tungsten on the other).
3. The gates are read at pore scale (box blur of face width / 120), so they flicker on pores and
   stubble and print texture into the shade.
4. The shade template peaks in the outer third of the face, i.e. at the silhouette, so the face
   edge darkens against the background instead of the hollow under the cheekbone.

**Options for the skin gate.**
1. *Chosen: MediaPipe Selfie Multiclass, FACE_SKIN class (and BODY_SKIN for under the jaw).* Already
   in the SegmentationCatalog (Apache 2.0, downloaded on first use like the People mask for Relight,
   16.4 MB, about 50 ms on the S25). It is run on the face crop (wide margin), not on the whole
   photo, so a face fills the 256×256 input instead of 40-60 px of it. The class map is refined with
   the masks engine's guided filter at face width / 60 with the photo as guide, so it follows the
   jaw and hairline at pixel level and is smooth at pore level. It knows hair, beard and background
   from skin by learned appearance, not by brightness or warmth, so faults 1 and 2 go away.
2. *Better colour gates* (chroma-normalised likelihood, smoothed). Kept only as the fallback when the
   model can't be had (downloads off, no network): skin likelihood computed on a guided-smoothed copy
   of the photo (face width / 60), a lenient darkness floor at 0.25 × the median skin luma (a 50%
   side-light gradient stays well above it; dark hair is mostly below it), no warmth gate. The
   fallback is reported in the step note so the self-test shows which path ran.
3. *Landmark geometry alone* (oval polygon, no colour). Rejected: the oval reaches past the cheek
   into hair and background by several percent of face width, which is exactly the wall fault of
   1.23.26.

**Shade template, from the ML Kit contours.**
- Under the cheekbone: a band from the oval point level with the eye line on each side (by the ear)
  toward the mouth corner, stopping 40% of the way, about 0.07 face widths wide, feathered over a
  tenth of the face.
- Under the jaw: a band on the neck just outside the lower oval (below the mouth line), BODY_SKIN
  mask only.
- Temples: the oval's sides between brow level and the hairline.
- Inside the face, weight 0 in the outer 4% of face width from the oval, ramping to full by 10%, so
  the silhouette against the background does not move.
- The highlight strip (forehead centre, nose bridge, chin) stays, at a quarter of the shade strength.

**How it is applied.** In linear light, as a multiplicative exposure on all three channels, so hue
and saturation hold and a dark cheek and a lit cheek get the same change in stops:
`gain = 2^(−0.35 · amount · shade · skin + 0.09 · amount · light · skin)`. No darkness or warmth term
inside the loop. Cost: one model run on the crop (about 50 ms), one guided filter at the crop size.

**Proof planned.**
- Background next to the face (the self-test band) moves by more than 3 levels in under 0.1% of its
  pixels (was 1.0%).
- Side-lit face (50% shading gradient across the face): the shadow cheek's change in stops is within
  25% of the lit cheek's. Fails on 1.23.27.
- Silhouette ring (2% of face width inside the edge) changes at most half as much as the hollow band.
- High-pass variance of the gain map at face width / 120 is under 10% of its mean (no pore print).
- Tiles at 100% on face19 and on a side-lit face; the no-model fallback runs the same tests with
  looser limits written in the test.

### 1.23.28 as built (commit e358c29) and measured

Changes from the note above, found while building:
- The hollow's start is the **skin's own edge** (walked out from the eye along the eye line), not the
  outline point: an outline that overshoots the cheek put the start on the wall, where the edge
  ramp cut it.
- The start is at **tragus height** (a third of the way from the eye line to the mouth), not eye
  level: from eye level the band sat on the cheekbone itself, right under the eye (face19).
- The band runs **55%** of the way to the mouth corner (about the mid-pupil line), not 40%: the
  first 10% of the face width from the edge is inside the silhouette ramp, which left only a short
  blob at 40%.
- The side-lit test uses **three stops** (an eighth of the light) on the far cheek. At one stop
  1.23.27's gates did not bite on the synthetic face; at three they cut the shadow half to 34%.

Measured (ContourProofTest, synthetic portrait with an outline a quarter wider than the skin):

| Proof | Limit | 1.23.27 | 1.23.28 model | 1.23.28 fallback |
|---|---|---|---|---|
| Wall pixels moved > 3 levels | < 0.1% | 0.013-0.084% | 0% | 0% |
| Side-lit, shadow vs lit cheek (stops) | ≤ 25% (fallback 35%) | shadow half 34% of lit half | -0.301 / -0.301 EV | -0.301 / -0.301 EV |
| Silhouette ring vs hollow | ≤ 0.5 | 0.067 vs 0.053 EV (1.27) | 0.000 vs 0.301 EV | 0.000 vs 0.301 EV |
| Pore print (high-pass / mean) | < 10% | 1.1-1.3% | 0.8% | 0.8-1.0% |

face19 (fallback path, hand-placed landmarks; the model can't run off the phone): peak shade
0.33 EV (1.23.27: 0.58), wall moved 0 of 130 833 px, pore print 1.2% (1.23.27: 3.9%); with the left
side three stops down, the shadow side keeps its shade (1.23.27 lost 45% of it). Tiles:
/mnt/project-files/presetcam/gate-1.23.28/contour-face19-plain-and-sidelit.jpg (not in the repo).
The model path on real photos is checked on the emulator and the phone run.

### Supervisor's six points on the note (applied)

1. Hollow start: halfway between the eye line and the nose base (ML Kit NOSE_BOTTOM) when the
   nose contour is there; a third of the way to the mouth otherwise (the same height on an average
   face). Reach stays 55%, not 40%: from the skin's edge, the first 10% of the face width is inside
   the silhouette ramp, and at 40% only a short blob was left.
2. Pose: sin(yaw) from where the nose base (or the eyes' midpoint) sits between the outline's
   sides; the far cheek's band width and strength are scaled by cos(yaw) (never below 0.6), the near
   cheek keeps the full band. Test: a face turned 30 degrees gets far/near 0.83 (cos 30 = 0.87,
   after the soft blur).
3. Light strip shoulder: no lift above linear luminance 0.7, full below 0.5. Test: a nose highlight
   at linear 0.85 has its 99th-percentile luma unchanged at 100 (limit +2 levels); face19 skin p99
   229.7 before and after.
4. Cost: the skin model runs once per face per photo for the editing session (SkinMaskStore in
   PhotoEditor, on the unedited photo); every later render reads the kept masks. The runs and their
   time go to the diagnostics log ("Contour skin masks: N face(s) in T ms") for the phone gate.
   Overlapping face crops take the larger mask, never the sum (SkinMaskStoreTest).
5. The kept masks are planes in photo coordinates, readable by the live Beauty preview (L1).
6. Guided filter eps 1e-3 on 0..1 luma (about 0.032 squared). Mask tiles at the beard line, the cheek
   against the wall and the sideburn: gate-1.23.28/contour-face19-skin-mask-tiles.jpg (colour
   fallback; the hand-placed outline cuts the lips and forehead, not the mask).

### Second review of 1.23.26 (supervisor CHANGES, Dec 28 23:30): reworked

What the review asked: a tapered Gaussian hollow (steepest slope at most 0.03 EV per 1% of the
face width, both ends taper); the 4-10% edge ramp only against background, 2-5% against hair or an
ear; the mask key following pixel geometry (Upright, Slim, liquify before Contour; Slim 100 and
Upright 10 degrees keep 0% wall pixels); the loop over the face box with no allocation per pixel,
LUT for toLinear/toSrgb; phone timing per face.

**Hollow.** A tilted Gaussian on the line from where the skin ends at the ear to the mouth corner:
sigma 0.10 of the face width along it, 0.073 across (times cos(yaw) on the far cheek). A Gaussian
of peak A rises at most 0.6065 A / sigma, so 0.35 EV across 0.073 W is 0.029 EV per 1%. No flat
core: the share of the profile within 90% of the peak over the share within 50% is 0.28-0.30 (bar
0.5); both ends fall below 20% of the peak. The deepest point sits 34% of the way along, but never
nearer the skin's edge than 18% of the face width, nor past 70% of the way to the mouth corner,
because of the edge rule below.

**Edge.** Every non-face pixel in the face's box is labelled background or soft (hair, an ear, the
neck: the model's hair, face or body skin outside the outline; on the colour path, dark pixels
under half the face's median luma or skin-coloured ones). A two-pass chamfer distance (steps 1 and
sqrt 2) gives each face pixel its distance to the nearest label and which label it is; the share
of background is blended along the edge over 8% of the face width so the fade changes smoothly
where a cheek's wall meets a sideburn. Holes in the skin (eyes, brows, nostrils, lips) start no fade:
only seeds linked to the box's border count, so no ring of lighter or darker skin forms around them.

A fixed 4-10% ramp times a 0.35 EV hollow rises at 0.09 EV per 1%, three times the cap, wherever the
hollow meets the silhouette. So the fade is a slope allowance instead: from where it starts (4% in
against a wall, 2% against hair, blended between), the shade may grow by at most 0.025 EV per 1%,
and the hollow is the soft minimum of its own value and that allowance (the soft minimum's slope is
a blend of the two, so it never outruns the cap). The light strip keeps the 4-10% / 2-5% ramp, and
gives way where the hollow's tail reaches it (the two would otherwise steepen each other).

**Masks follow the pixels.** Crop & rotate and Upright run after the develop steps, so Contour
always shades the unturned photo and its masks are in its geometry; the turn moves face and mask
together. Steps that move or replace pixels (Slim and every reshape, Body slim, the eraser, Heal,
Remove: EditTool.changesWhereSkinIs) before a Contour make PhotoEditor read the skin masks again on
the photo as they left it, kept under a key of that photo and those steps (not Contour's own
slider). Hair now comes from the same Selfie Multiclass run (no extra model).

**Measured (unit fixtures, both paths unless noted):**

| Check | Bar | Result |
|---|---|---|
| Steepest slope inside the face | <= 0.03 EV per 1% | 0.0285-0.0287 |
| Steepest slope in the wall fade / hair fade | <= 0.03 | 0.0270-0.0284 / 0.0273-0.0285 |
| At an eye, brow, nostril or lip (colour gate's own edge, in the photo) | reported | 0.085 |
| Flat core (within 90% / within 50%), along and across | < 0.5 | 0.26-0.30 |
| Wall side moved at 3% of the face from its edge | < 0.005 EV | 0.000 |
| Hair side moved at 1% / 1.5% | < 0.005 / < 0.02 | 0.000 / 0.007 |
| Hair side at 3.5% (fade starts nearer against hair) | deeper than wall side | -0.056 vs -0.008 EV |
| Slim 100: wall pixels moved, mask read after Slim | 0% | 0.000% (the unedited mask calls 2 197 wall pixels skin) |
| Upright 10 degrees after Contour: wall moved | 0% | 0.000% |
| Wall moved, plain and side-lit | 0% | 0.000% of 53 608 |
| Side-lit: shadow vs lit cheek | gap <= 25% | 0.0% |
| Turned 30 degrees: far / near | about cos 30 | -0.267 / -0.294 (0.91) |
| Pore print (high-pass / mean) | < 10% | 0.5-0.9% |
| Shiny nose p99 | unchanged | 236.8 -> 236.8 |
| Peak shade at 100 | | 0.29-0.30 EV (was 0.35: the slope allowance near the edge) |
| Lit-cheek sample, 9-14% in from the edge | contour present | -0.166 / -0.178 EV (bar lowered from -0.2 to -0.15: the cap allows about 0.17 there) |

The trade: with the cap applied at the edge too, the hollow is about 15% lighter at its peak and
about 45% lighter within the first 14% of the face from the silhouette than 1.23.26. That is what a
0.03 EV per 1% cap with a 4% start allows; the image-quality reviewer judges whether the strength is
enough on the phone photos.

The jaw shade under the outline (model path, on body skin only) is a deliberate exception: it rises
over 3% of the face at the jaw line, where the photo has its own edge (about 0.1 EV per 1%), and
fades down the neck over 4-12%.

**Cost.** One pass over the face's box only (the outline grown by 17%), no allocation per pixel;
gains through the ColorMath tables (4 096-entry decode, 8 192-entry encode). JVM, best of six:
face 260 px 38 ms (model) / 49 ms (colour); face 650 px 106 / 243 ms. The phone's own time per face
is in the self-test zip as render_ms_per_face on each portrait case.

## Rounds 3 and 4: the cheekbone band's shape (image review IQ21, Dec 29)

### Round 3 (measured by the image reviewer on his face; never committed alone, it ships in the same commit as round 4)

What changed from 1.23.28: shade at 100 is 0.30 EV (0.35 reached -0.35 EV on his face, judged
too strong); the hollow's peak sits 0.21 face widths in from the edge by the ear (it was a third of
the way to the mouth corner, which left only the band's inner half); sigmas 0.13 along toward the
ear, 0.10 toward the mouth, 0.068 across, foreshortened on the far cheek by cos(yaw) only in the
part that lies across the face. Over a beard the band moves up toward the cheekbone (at most 0.08
face widths, the least lift that keeps nearly all the skin it can reach). Contour can hand back
its template (shade before the skin cut) and its skin mask, for the sheets and the phone zip.

Reviewer's numbers (16:35 UTC): right peak 0.299 EV, slider 50 half; right band axis 142 deg
(ear-top to mouth corner); left band aspect 1.75-2.04; beard 0 EV; hue moves <= 0.2 deg; slope
<= 0.020 EV/px; profile temple ramp ~80 px with no edge; synthetic 30 deg L/R 0.90. **Fail:** the
near (right) cheek's shade was an oval patch: long/short (second moments) 1.42 at EV < -0.05, 1.49
at < -0.10, 1.53 at half depth, box 146 x 145 px. Bar >= 1.6 on all three.

### Round 4: run the band to the nasolabial fold

**Cause.** On the near cheek of a turned head the band's ear end meets the edge fade (the shade
may only grow 0.025 EV per 1% of the face from 4% in), which cuts it square at full width; the
inner end stopped early because its sigma was 0.10 face widths whatever the cheek's length. What
was left was about as long as it was wide at low depth. The face's outline alone reproduces it:
the reviewer's face rebuilt from its landmarks as plain skin, with a moustache, beard and
sideburn, gives 1.43 / 1.50 / 1.54 on round 3 code, against 1.42 / 1.49 / 1.53 on the photo.

**Design.** The reviewer offered two ways: an end taper on the ear side, or a longer band toward
the mouth corner stopping at the nasolabial fold. The ear side can't gain length: the edge fade
is the wall rule and the slope cap, and an end taper only shortens the band there (tried: 1.30 /
1.42 / 1.52, worse). So the band runs on toward the mouth:

- The fold crosses the band's line about 0.04 face widths short of the mouth corner (it passes
  just outside the corner). The inner sigma is set so the band's visible end, a sixth of its
  depth (sqrt(2 ln 6) = 1.89 sigmas), lands on the fold: (fold - peak) / 1.89, kept between 0.10
  (round 3, which a frontal face's short cheek still gets) and 0.16 face widths. It ends as a
  Gaussian, not a cut, so no slope rises past the cap and the mouth corner is untouched.
- Across, sigma 0.064 instead of 0.068: at 0.30 EV the steepest slope across is 0.028 EV per 1%
  of the face (cap 0.03). A narrower band at the same depth is what makes it read as a stroke;
  0.062 measured 1.77 but left 0.0007 of slope margin, so 0.064.
- Not changed: peak depth and position, the ear side, the edge fade and slope allowance, the
  temples, the light strip, the beard lift, the far cheek's cos(yaw).

**Measured** (face19 photo sheets, same measure as the reviewer: EV = log2 of linear luminance,
7 x 7 mean, connected region around the right cheek's deepest point; my tool reproduces the
reviewer's round 3 numbers exactly):

| Check | Bar | Round 3 | Round 4 plain | Round 4 side-lit |
|---|---|---|---|---|
| Right long/short at EV < -0.05 | >= 1.6 | 1.42 | 1.71 | 1.69 |
| Right long/short at EV < -0.10 | >= 1.6 | 1.49 | 1.92 | 1.88 |
| Right long/short at half depth | >= 1.6 | 1.53 | 2.05 | 2.01 |
| Right box at EV < -0.05 | | 146 x 145 | 174 x 161 | 172 x 160 |
| Right peak, slider 50 / 100 | ~0.30, half | 0.150 / 0.299 | 0.151 / 0.299 | 0.149 / 0.299 |
| Right band axis (half depth) | ~142 deg | 142 | 144 | 144 |
| Left band long/short (-0.05 / -0.10 / half) | 1.75-2.04 kept | 2.04 / 1.75 / 1.89 | 2.12 / 1.82 / 1.98 | 2.19 / 2.12 / 2.20 |
| Beard (dark pixels below the mouth), abs EV p99 | 0 | 0.0000 | 0.0000 | 0.0000 |
| Hue in the shade core (EV < -0.2), median shift | <= 0.2 deg | 0.13 | 0.14 | 0.13 |
| Steepest slope, right cheek (7 x 7) | <= 0.020 EV/px | 0.0064 | 0.0067 | 0.0072 |
| Temples and forehead (rows above the eyes) | unchanged | | 0.000 EV difference | 0.000 |
| Synthetic 30 deg turn, far / near | ~0.90 | 0.88* | 0.88 | |
| Profile photo: temple ramp | unchanged | | 0.000 EV difference above the cheek | |
| L/R peak on face19 (colour fallback) | phone zip, >= 0.75 with the model | 0.56 | 0.55 | 0.57 |

*Round 3 code rendered now gives 0.88 by this measure; the 0.90 sheet in iq-sheets was rendered
earlier (11:00). Round 4 doesn't change the turned fixture: near -0.279 / far -0.245 EV in
ContourProofTest, against -0.280 / -0.245 on round 3.

On the profile photo the near cheek's band now runs further forward along the cheek and stops at
the beard; the temple shade is identical.

Unit fixtures (both skin paths): steepest slope inside the face 0.0294 / 0.0286 EV per 1%
(round 3 0.0290 / 0.0281; cap 0.03); flat core 0.31-0.32 along and across (bar 0.5); wall moved
0.000%; side-lit gap 0.0%; pore print 0.5-0.7%; shine p99 unchanged; frontal fixture band
long/short 1.82 / 1.81 / 1.83 (round 3 1.79 / 1.77 / 1.80).

**Tests.** ContourBandTest:
- theNearCheekOfATurnedBeardedFaceIsABandNotAnOval: the reviewer's face rebuilt from its outline
  (no photo); all three long/short >= 1.6, peak 0.28-0.32 EV, aimed within 20 deg of the mouth
  corner, beard untouched. Round 3: 1.43 / 1.50 / 1.54, fails. Round 4: 1.76 / 1.98 / 2.08.
- theNearCheeksBandStopsAtTheNasolabialFold: the same face clean-shaven; halfway to the corner the
  band still holds at least 40% of its depth (round 3 -0.089 of -0.298 EV, fails; round 4 -0.164),
  at the fold at most a sixth (round 4 -0.043), the mouth corner untouched (0.002).
- theHollowIsASlantedBandAimedAtTheMouthCorner now checks all three levels, straight and turned.

**Sheets** (his photo, never in the repo): /mnt/project-files/presetcam/gate-1.24.0/contour/
- contour-face19-{plain,sidelit}-right-cheek-2x_orig-r3-r4_levels-r3-r4.png: original, round 3,
  round 4 at 100, then the levels (blue EV < -0.05, green < -0.10, red half depth) for each.
- r4/ (and r3/ for comparison): the full set the reviewer measured: face19 plain and side-lit
  orig / 50 / 100 / map, both cheeks at 100% with difference x4, template and skin mask, profile
  photo, synthetic 30 deg turn. The face19 and turned sheets were rendered again from the committed
  code (Dec 30) and measure the same as the table.

Still open for the phone zip (not part of this round): L/R with the model's skin mask (bar 0.75;
0.55-0.57 with the colour fallback), and the shade map and mask overlay in the self-test export.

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

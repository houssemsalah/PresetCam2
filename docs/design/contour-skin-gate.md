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

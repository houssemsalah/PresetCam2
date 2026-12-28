# Head size: the whole head, hair included, and a clean photo edge

Version 1.23.26. Dec 25 review, line 94: Head at 50 moved 24.5% of the face crop, and at -100 the
hair above the forehead was stretched into streaks.

## Measured problem
- The warp outline was an ellipse 0.62 x 0.82 face widths, 0.12 face widths up. On the staged face
  and on Houssem's selfie it crossed the hair, so the ring between the outline and the fixed
  boundary stretched the hair band.
- Once the outline was big enough to take in the hair, it reached the top of the photo; shrinking
  then pulled the edge row inwards and repeated it as a stripe band.

## Fix
- Outline 0.75 x 1.0 face widths, 0.18 up, ring 1.45 (FaceReshaper HEAD_*).
- When shrinking only, each point's move fades to nothing within 6 x its own move of the photo's
  edge (HEAD_EDGE). Growing is not faded: a face near the side edges still grows.

## Proof
- HeadSizeTest.aSmallerHeadKeepsTheHairDetailAtThePhotosEdge: hair detail at the top stays above
  85% of the original at -100, -50, 50, 100. The old code fails it (2.94 vs 4.21 at -100).
- HeadSizeTest.theHeadVisiblyChanges: more than 5% of pixels change by over 12 levels at -100,
  the top row by under 3.
- FaceReshaperTest.headSizeGrowsAndShrinksTheWholeHead still passes.
- Looked at -100, 50 and 100 on the staged face: natural, no streaks.

# Colour grading near black and white

## Problem
The Dec 25 review rated colour grading 7/10: "tints pure white and black". Measured on a grey
ramp with a full-strength tint (1.23.25):

- Shadows teal 100: grey 8 became (0, 11, 12) and grey 16 became (0, 19, 21). The red channel
  is crushed to 0, so deep shadows turn into flat cyan blocks with no detail in that channel.
- Highlights orange 100: grey 245 became (255, 242, 238) and 230 became (252, 223, 213). Red
  clips to 255 just below white, so near-white skies and walls band.

Pure 0 and 255 already stayed neutral. The cause is the gamut fit: near black and white the room
for colour is tiny, and the fit let the tint use all of it, so one channel always hit the edge.

## Design
`DevelopColour.fit` takes a `room` share. Grading passes `GRADE_ROOM` (0.5): an added tint may
use at most half the colour room at that lightness. Colour the pixel already had is kept
(`cMax = max(min(base, room), room * cMax)`), so grading never desaturates a colourful pixel.
The GLSL mirror is `fitChromaRoom` in DevelopShaders; every other caller keeps room 1.

## Proof
GradeEndsTest (fails on 1.23.25 at both ends, passes now):
- 0 and 255 stay exactly neutral for five strong tints.
- Greys 3 to 32 keep every channel at 30% or more of the grey (teal 8 is now 4, 10, 10).
- Greys 230 and 245 stay at or below 252 in every channel (orange 245 is now 250, 244, 242).
- The tint still shows: teal at 64 is G minus R 25, orange at 192 is R minus B 52.

## Limits
A tint near the ends is now gentler than before by design; mid-tones are unchanged.

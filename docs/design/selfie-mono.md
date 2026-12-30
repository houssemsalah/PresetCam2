# IQ11 (part 1): Selfie B&W crushed shadows and pushed highlights

## What the photo showed
PRE-SHOT-39 (Selfie B&W, front camera, 1.23.24): the beard, hair, black shorts and the dark clothes on
the sofa had no texture (10% of the frame at or under 16, against 1-2% in the colour selfies of the
same room, PRE-SHOT-18/19/20), while lit skin and the white top sat close to the white wall.

## Root cause (proven from data)
Selfie B&W ran **Rich contrast**, a colour look, under the black-and-white switch, with the orange
filter as a raw channel mix (0.55 R, 0.40 G, 0.05 B).
- Rich's curve keeps 73% of each shadow value (10 -> 7.3, 20 -> 14.7) and lifts the upper mid-tones
  (192 -> 210, 224 -> 235). In colour, saturation keeps dark areas apart; in black and white the
  tone is all there is, so dark texture loses a quarter of its contrast and skin is pushed up.
- The channel mix adds a second push on skin (red is its strongest channel) and drops a blue top to
  0.44 of its grey.
- Rendering the old grade on the colour selfie PRE-SHOT-18 reproduces the shot: dark shorts 18 -> 11,
  sofa 54 -> 38, 3.4% of the frame at or under 10 (source 1.0%). The phone shot is darker still
  because it predates the 1.24.0 toe fix (Rich then halved values below a quarter).

## Options
1. **Change Rich's toe for everyone.** Rejected: Rich is a reviewed colour look; its 27% shadow drop
   is right in colour, and every colour preset on Rich would change.
2. **Make the shader's B&W switch tone-aware** (soften any colour look's toe when black and white is
   on). Rejected: changes the shader for every look and every preset with the B&W chip, can't be
   checked off the phone, and the orange channel mix would stay.
3. **A black-and-white look for faces, Portrait mono, and Selfie B&W on it.** Chosen. It is baked
   into the LUT like every look (no shader change), so preview, photo and the CPU twin match.
   - Orange filter on luminance, the way Lightroom's B&W mixer works and as Mono red filter already
     does: reds and oranges up to about 0.4 stop in proportion to their colour, blues down about
     half a stop; greys untouched.
   - Tone keeps 95% of every shadow value (true black stays black, no fade), contrast in the
     mid-tones (0.75 -> 0.78), and a shoulder from 0.9 so a white top and lit skin keep their shading.
   - Grain stays 0.08 in total (0.06 in the look, 0.02 in the preset).
   - Kept clear of the other two B&W looks (mean ΔE2000 3.2 to Toned mono, 3.3 to Mono red; the bar is 3.0).

Mono street (street contrast) and Cinematic B&W (video) keep Rich under B&W: deep blacks are their
intent and neither was in the review.

## Results on PRE-SHOT-18 (full 25 MP, CPU twin of the shader)
| | p1 | p5 | p10 | at or under 10 | at or under 5 | skin p99 |
|---|---|---|---|---|---|---|
| plain grey | 11 | 20 | 30 | 0.97% | 0.08% | 187 |
| old Rich + B&W | 7 | 12 | 21 | 3.51% | 0.43% | 215 |
| new Portrait mono | 10 | 19 | 29 | 1.27% | 0.16% | 203 |

Test colours (8-bit, plain grey -> old -> new): black cloth 12.1 -> 8.7 -> 11.5; beard 27.4 -> 22.7
-> 26.5; white top 238.3 -> 245.1 -> 238.1; mid skin 148.8 -> 167.2 -> 169.3; blue top 88.7 ->
39.3 -> 74.4. Sheets: /mnt/project-files/presetcam/gate-1.24.0/iq11-bw/.

## Test
`PortraitMonoTest` (4 tests): dark colours keep at least 92% of their grey level and beard strands
90% of their contrast; a white top is not pushed past its grey and lit skin keeps 70% of its shading
under it; the orange filter lifts skin at least 8% and keeps a blue top between 75% and 95%; greys
unchanged. All four fail on the old preset (0.72 kept, white top 245, blue 0.44).

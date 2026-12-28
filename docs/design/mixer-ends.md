# Colour mixer and B&W mix at their ends

## Problem
Dec 25 runs: on the self-test chart, Yellow, Green and Aqua at +100 turned the whole patch flat white
(255, 100% clipped) in both the colour mixer's luminance and the B&W mix. Yellow luminance +100 also
lost its colour (saturation 0.72 to 0), and on the phone's GPU the same setting came out black
(18 dB against the reference).

## Cause
Both mixers brightened by a plain multiply (OKLab L by 2^(s/3), B&W luminance by 2^stops) and then
clamped. A light colour has no room for a multiply: it hits white and every pixel of it lands on 255.
At L = 1 the gamut fit found no room for colour (cMax 0), fell through and returned the full chroma,
which the clamp turned into an arbitrary colour on the CPU and black on the GPU.

## Design
- Brightening uses `lighten(v, g) = g v / (1 + (g - 1) v)`: strongest near black, easing toward white,
  never reaching it. Gains are set so mid grey moves exactly as before (MIX_LIFT 0.766 at L 0.5,
  MONO_LIFT 1.41 at 18% grey). Darkening keeps the multiply, which never clips.
- The gamut fit never returns more chroma than fits: `min(target, max(cMax, knee))` when there is no
  room left.
- GPU shader mirrors both; the start-up GPU check gains two cases at the mixers' ends
  ("mixerEnds", "blackAndWhiteEnds"), so a phone whose GPU gets them wrong falls back to the CPU.

## Results (test chart, patch mean luma, -100 / 0 / +50 / +100)
| | before | after |
|---|---|---|
| Yellow luminance | 141 / 195 / 228 / 255 (100% white) | 141 / 195 / 206 / 216, 0% white, colour kept (sat 0.63 of 0.72) |
| B&W Yellow | 137 / 199 / 239 / 255 (100% white) | 137 / 199 / 218 / 232, 0% white |
| B&W Green | 125 / 182 / 219 / 255 | 125 / 182 / 205 / 223 |
| Blue luminance | 64 / 96 / 116 / 139 | 64 / 96 / 116 / 136 (darker colours unchanged) |

## Tests
`MixerEndsTest`: every band, both mixers: under 1% pure white at +100, brighter step by step, +100 at
least 8 levels over 0; Yellow, Green and Aqua luminance +100 keep 75% of their saturation. Fails on the
old code on all three tests.

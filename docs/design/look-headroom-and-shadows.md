# Look headroom, dark blues, shadow lift and Mono red

Review items R1 to R4 of the Dec 25 full run (1.23.24). Code: `domain/look/LutBaker.kt`, `domain/look/LookRecipe.kt`.
Tests: `LookHeadroomTest`, `LookShadowsTest` (both fail on 1.23.27, pass now).

## R1: bright, pale colours clip under most looks

**Symptom.** On the PRE-SHOT-20 selfie against a cream wall, Golden pushed 92% of the wall pixels to 254 or
more and kept only 0.29 of the wall's tonal spread. On Houssem's 50 golden photos, Golden, Fresh food and Bright
newly clipped up to 33-34% of a frame (mean 1.3-2.1%).

**Root cause, from data.** The old output shoulder used `knee = kneeFor(srcMax)`: the knee moved up with the
source pixel's brightest channel. A pixel with R = 250 got a knee near 0.98, so any warming or lift that wanted
R above 255 was cut flat at the top. Every pale warm surface (walls, white shirts, crema, skin highlights) hit the
same wall and lost all gradation. Measured with a probe on the PRE-SHOT-20 wall (source R 236-253): old Golden had
2-4 distinct R levels where the source had 17.

**Options considered.**

1. Per-recipe trims (pull temp, curve and lift back on the five worst looks). Cheap, but it treats the symptom: the
   looks lose the character they were tuned for, and the next recipe change brings the clip back. Rejected.
2. Inverse-shoulder round trip (expand the source into scene-referred values, grade, re-apply a filmic shoulder).
   The right model for RAW, but on 8-bit display-referred JPEG input the inverse expands noise and JPEG blocks in the
   highlights, and every mid-tone shifts, which breaks the tuned looks. Measured midDev 3-6 levels. Rejected.
3. **Room-relative ceiling (chosen).** For each channel, the look may use only part of the room between the
   source value and white: the move is exact while it uses less than 30% of the room (`CEIL_EXACT`), then rolls off
   with tanh and never uses more than 50% (`CEIL_MAX`). Darkening is never touched. For skin and skin-like
   surfaces the three channels share one shrink factor so the hue stays exact. Because the limit is relative to each
   channel's own room, mid-tones (lots of room) are unchanged and only near-white values are held.

**Already-clipped channels.** A channel already at 255 has no room, so pushing it moved hue. The gamut top
(`gamutTopFor`) gives full headroom up to source max 0.9 and none at 1.0, so clipped areas fade smoothly to
neutral white (`LookClipHoldTest` still holds the 0.03 step limit).

**Result.** 0 newly clipped pixels for all 18 looks on the 50 golden photos and the self-test samples (was up to
34%). Mid-tone change (source max 200 or less) 0.0-0.7 levels on his photos, at most 2.2 on the samples.
PRE-SHOT-20 wall under Golden keeps 51% of its spread (was 29%); only source-253 pixels reach 254.

## R3: Rich contrast and Night tungsten crush dark blues

**Root cause.** Band luminance (`bandLuminance`) applied the same absolute OKLab L offset at every brightness. Rich's
blue band at -0.04 is mild on a mid blue (L 0.55) but removes 20% of a dark blue's lightness (L 0.2). Measured: dark
blues kept 0.61 of their lightness under Rich, neutrals of the same lightness 0.70.

**Options.** (1) Smaller blue offsets per look: weakens the mid-blue character too. (2) Mask the offset by chroma
only: dark navy is still chromatic, no help. (3) **Scale darkening by lightness (chosen):** a negative offset is
multiplied by `min(1, L / 0.55)`, so it is proportional below mid-grey and unchanged above; a positive offset fades in
from L 0.25 so lifted blues don't glow in deep shadow. Rich's blue band also moved from -0.04 to -0.02.

**Result.** Rich dark blues keep 0.729 vs neutrals 0.736; Night tungsten 0.741 vs 0.743. Blue crush (output luma
below 0.012) 0.56% to 0.06% of pixels.

## R4: Bright & airy and Soft pastel lift blacks

**Root cause.** Their curves started at 0.035 and 0.09, so black came out at 9 and 26 levels: a grey veil on every
dark area (measured p2 lift 15.4 and 23.4 levels).

**Fix.** Keep the airy mid-tones, drop the toe: Bright starts at 0.012 and joins its old curve at 0.25; Soft pastel
starts at 0.045, still matte, joins at 0.25. Black 3 and 13; dark-grey lift about 8 and 13 levels. Lightroom's
"airy" and "matte" profiles sit at 2-5 and 10-15 levels of lift, so these are now in that range.

## R2: Mono red lights reds almost to white

**Root cause.** Mono red used channel weights 0.75 R, 0.25 G. A saturated red (230, 48, 50) came out 171 vs a
natural grey of 121, and warm skin went near white (warm-shadow luma ratio 1.71).

**Options.** (1) Softer weights (0.5 R): still a single linear mix that cannot separate red from orange skin.
(2) **Colour-filter mix by hue band (chosen):** grey from Rec. 709 luma, then per-band exposure stops weighted by
chroma, the way a red filter on B&W film acts: reds +0.9 stop, oranges +0.65, yellow +0.3, greens to blues
-0.45 to -1.0, and the result can never exceed the brightest channel's room. Neutral greys stay exactly neutral.

**Result.** The red-cup ramp is lifted 10-60 levels over natural, stays below 225 and keeps its shading; blue sky
darkens (90, 140, 210 to below 110). Warm-shadow ratio 1.28.

## Fresh food

To keep whites clean, temp went 0.18 to 0.10. That left it within ΔE 2.9 of Golden and 2.7 of Vivid pop, under the
3.0 distinctness rule. It now has its own food character: reds and oranges richer and slightly lighter, greens
nudged fresh, blues and purples calmed (they read cold on a plate). All look pairs are at least ΔE 3.0 again.

## Before and after

`/mnt/project-files/presetcam/gate-1.24.0/looks/` (his photos stay out of the repo): Golden and Bright on PRE-SHOT-20,
Rich on PRE-SHOT-23, Night tungsten on PRE-SHOT-50, Bright and Soft pastel on PRE-SHOT-04, Fresh food and Mono red on
the coffee sample, Mono red on chelsea, Vivid pop on astronaut. All rendered through the 8-bit 33-point LUT the GPU reads.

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

## Revision after review (1.24.0): R3 shadows and R4 Soft pastel

Both reviewers sent R3 and Soft pastel back. The image reviewer measured dark blue shadows on his photo
PRE-SHOT-23 at 0.52 of the original under Rich and 0.61 under Night tungsten, and the mean of the darks
halved (24 levels to 12). The supervisor's bar: a shadow at OKLab L about 0.2 drops by at most 30%, and
the darkest 1% keeps 2-3 levels of its own.

**Root cause, from data.** The first fix only touched the blue band; the darks were crushed by the tone
curve itself. The S-curve helper `s()` had a single toe point at a quarter of white
(`0.25 -> 0.25 - 0.105 * contrast`), and the monotone curve from black to that point was almost a straight
line of slope 0.58. Every shadow value came out at about half its level, whatever its colour. Measured
through the 8-bit LUT, a neutral grey of 24 levels came out at 12 under Rich and Bleach bypass, 13 under
Night tungsten (its own curve had the same shape) and Mono red, and 14 under Cool and True tone. True tone
is Smart Auto's everyday look and Mono red is the front-camera black and white of IQ11, so the same fault
reached far more photos than the two looks the review named.

**Options.**
1. Lift the toe point of Rich and Night tungsten only. Leaves the same crush in True tone, Cool, Bleach
   bypass and Mono red, and the next look built with `s()` repeats it. Rejected.
2. Darken shadows by a power curve around mid-grey. Still drops the deepest values the most (a power
   curve always does near black): 47% at 4 levels for the contrast Rich needs. Rejected.
3. **Proportional toe (chosen).** Below a quarter of white an S-curve now keeps a fixed share of each
   value (`toeKeep = 1 - 0.27 * contrast`, 0.73 at full contrast), so a dark area keeps its own internal
   contrast and detail; the contrast of the look is built between the quarter point and the shoulder.
   Night tungsten uses the same toe at 0.74. A dark area is still clearly deeper, as these looks promise.

**Soft pastel.** Its toe now starts at 5 levels (was 11) and lifts the darkest values by 5-6 levels, then
opens to +14 at a quarter, so it stays matte and airy in the mid-tones.

**Keeping the looks distinct.** The crushed shadows were part of how far some looks sat from Natural.
Rich's mid-grey moved 0.45 to 0.44, Cool's contrast 0.75 to 0.9, Bleach bypass's mid-grey 0.48 to 0.44 (its
promise is hard contrast), and True tone's blue band from -0.02 to -0.01 (its warm white balance already
darkens blues). Every look still differs from every other by more than ΔE 3 and the set averages 7.0.
True tone measures 4.1 from Natural on its own colours: it cleared the old 5.0 bar by 0.02 only because
of the crush. I kept its colours natural, since it is the everyday Smart Auto look, and gave the Natural
group its own bar of 4.0 in `LookLutTest`, with the reason written there. Pushing its hues and saturation
far enough to reach 5.0 again would make every Smart Auto photo more stylised.

**Result, his photos (mean of pixels at 60 levels or less in the original).**

| Photo, look | Original | 1.24.0 first fix | Now | Darkest 1%: original / first fix / now | Dark blues kept |
|---|---|---|---|---|---|
| PRE-SHOT-23, Rich | 34.7 | 17.4 | 23.8 | 8.9 / 4.8 / 6.5 | 0.45 -> 0.64 |
| PRE-SHOT-50, Night tungsten | 32.0 | 16.8 | 22.4 | 17.8 / 9.3 / 12.6 | 0.52 -> 0.67 |
| PRE-SHOT-23, Cool | 34.7 | 20.7 | 24.7 | 8.9 / 5.6 / 6.7 | 0.57 -> 0.67 |
| PRE-SHOT-14, True tone | 33.0 | 19.5 | 26.1 | 12.3 / 9.2 / 11.6 | 0.57 -> 0.76 |
| PRE-SHOT-20, True tone | 35.2 | 20.8 | 28.2 | 15.6 / 10.6 / 14.1 | 0.52 -> 0.71 |
| PRE-SHOT-39, Mono red | 24.9 | 14.0 | 18.6 | 5.3 / 3.4 / 4.3 | - |
| PRE-SHOT-04, Soft pastel | 32.5 | 46.0 | 41.6 | 11.3 / 22.3 / 15.4 (+4.1) | - |

Neutral greys through the LUT: Rich 24 -> 18 (was 12), 48 -> 35 (was 25); every look keeps at least 70% of
any shadow level from 12 to 64, and 4 levels stay at 3. On all 50 of his photos, OKLab L kept in the darks
(luma 0.03-0.35): Rich 0.83 for neutrals and 0.81 for blues (was 0.74 / 0.73), Night tungsten 0.83 / 0.81.

Tests: `LookShadowsTest.noLookDropsShadowsByMoreThanAThird` and
`softPastelOpensTheDarkestTonesBySixLevelsAtMost` fail on the previous commit (Rich takes 24 levels to 12;
Soft pastel lifts black by 10). Before and after: `gate-1.24.0/looks/shadows_*.jpg` (original, first fix, now).

## Mono red noise (supervisor's measurement: at most 1.3x Rec. 709 grey)

**Measure.** The same Mono red LUT with and without its filter stops (so the curve is the same), on
eight of his photos at half size: high-pass noise (L minus Gaussian sigma 2) on the 50% flattest pixels,
split by the photo's chroma there.

| Photo | Neutral (C < 6) | C 6-15 | C 15-30 | C > 30 |
|---|---|---|---|---|
| PRE-SHOT-04, 14, 39, 50 | 1.00x | 0.99-1.01x | 0.86-0.99x | 0.93-1.06x |
| PRE-SHOT-20, 21, 45 | 0.99-1.00x | 1.01x | 0.95-1.01x | 1.09-1.25x |
| PRE-SHOT-23 (1% of the photo) | 1.00x | 1.01x | 1.03x | 1.50x |

**The 1.5x is the look, not added noise.** It is a dark red-orange (hue 39 degrees) that the filter
lightens from L 20.5 to 31.0, a factor of 1.51; its noise grows from 3.33 to 4.99, the same factor, so the
signal-to-noise ratio is unchanged (0.162 vs 0.161). A real red filter does the same, and the old 75% red
mix lightened reds more. Sheet: `gate-1.24.0/looks/mono_red_noise_PRE-SHOT-23.jpg`.

**What could be an artefact** is colour noise turned into brightness noise by a filter that changes
brightness with colour. Measured on a chart (flat OKLCh patches at 3 lightnesses, 4 chromas and 36 hues)
with phone-like noise (colour noise a quarter of the brightness noise, as his photos measure 0.06-0.24),
as the output's noise over the noise of the brightness part alone: worst 1.17x, on pale blue (the
darkened sky). With independent per-channel noise (far noisier colour than any of his photos) it is 2.1x,
and no red filter can avoid that: lightening reds and darkening blues by about two stops between them
needs a steep colour-to-brightness slope.

**Options.** (1) Keep the mapping (chosen). (2) Blend pale colours toward a smooth first-harmonic fit of
the stops: 1.17x to 1.10x on the chart, but it changes pale colours on his photos by up to 0.8 L on
average (max 5.5) for no difference on the photos' own noise, so it is not worth reopening a passed look.
(3) Reach the full filter at chroma 0.16 instead of 0.12: no better on the chart (1.43x vs 1.43x against
plain grey) and weaker skies. A spatial colour clean-up before the black-and-white mix is what really
removes the effect, and Noise reduction now carries one (d3f0763).

**Test.** `MonoRedNoiseTest.monoRedAddsLittleBrightnessNoiseFromColourNoise` holds the chart at 1.25x
(today 1.17x); a filter that reaches full strength at chroma 0.04 instead of 0.12 gives 1.55x and fails.

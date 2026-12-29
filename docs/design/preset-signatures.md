# Scene presets get a light signature

Review item R5 of the Dec 25 full run: 23 built-in presets used the plain Natural look, so photos from Landscape,
Portrait 3x, Night, Action and the rest looked the same as Daily; only capture settings differed. Every preset stays.
Code: `domain/DefaultPresets.kt`. Test: `PresetSignatureTest` (fails on 1.23.27: 23 plain presets, 1 signature).

## Options

1. **Filter tweaks per family** (warmth, vibrance, saturation in `FilterSettings`). Global controls: warmth is undone
   on skin by skin protection, vibrance pushes muted skin orange, nothing can treat sky, foliage or sodium light
   separately. Rejected.
2. **New per-scene looks** (Landscape, Portrait, Night recipes). Best control, but adds 6+ entries to the look picker,
   collides with the rule that every look differs from every other by ΔE 3, and touches picker UI the hub owns.
3. **Tuned looks at part strength (chosen).** Each family uses one of the existing looks, which already carry the
   skin rule, highlight headroom and gamut work, at the strength that makes it visible but still natural. The look and
   its strength show in the preset editor, so it is honest and editable. Same pattern as Golden hour (Golden 60%).

## Families

| Family | Presets | Signature | Mean ΔE vs Natural |
|---|---|---|---|
| Accuracy | Daily, Daylight RAW, Zoom 5x, Video 4K30, Smooth 60, Slow-mo 240, Slow-mo 120, Selfie natural, Moon | Natural | 0 |
| Outdoor colour | Landscape, Close-up / macro, Snow & beach | Vivid pop 50% | 3.1 |
| Clean lines | Architecture 0.6x | True tone 75% | 3.1 |
| People | Portrait 3x, Selfie portrait, Backlit portrait, Selfie night | Soft glow 35% | 2.5 |
| Kids & pets | Kids & pets | Bright & airy 45% | about 4.2 |
| Motion | Action, Sport 5x, Concert | Rich 50% | 2.3 |
| Night | Night, Tripod night RAW | Night tungsten 40% | about 2.1 |

ΔE is the mean OKLab distance (x100) over 736k pixels of the samples and 11 of his photos. Golden hour (Golden 60%)
is 3.5 for scale. Every two families differ by at least 1.5 on that set. Night was first 60%; on his indoor night
photo PRE-SHOT-50 it turned the warm curtains grey-blue, so it is 40%. Video presets stay Natural so footage grades
cleanly; Moon stays neutral grey.

## Check

`PresetSignatureTest`: only the accuracy presets stay plain Natural; every signature is 1.5 to 6 ΔE from Natural on
a 131-colour scene chart; every two families differ by at least 1.2. Before and after on his photos:
`/mnt/project-files/presetcam/gate-1.24.0/presets/` (his photos stay out of the repo).

## Revision after review: whites stay neutral (supervisor and image-quality expert, Dec 28-29)

The review measured warm and cool whites under the signatures: Architecture turned a white wall +17 warm (R-B in
8-bit), the People family +8 to +10, Snow & beach -18, Night -7, and greys took 1 to 2.3 OKLab chroma. The cause
is in the looks themselves: each recipe's warmth, split toning and white point move every colour, neutrals
included, and at part strength a neutral moves by part of that. Signature looks should change the mood of the
colours, not the colour of the light, which is white balance's job.

Options considered:

1. **Lower each signature's strength until whites pass.** Architecture would need about 25% to keep whites within
   6, which leaves it 1.1 from Natural: the signature disappears with the warm cast. Rejected.
2. **New neutral-white recipes for each signature look.** Doubles the looks to tune and the picker logic, and every
   later recipe change has to be made twice. Rejected.
3. **A neutral-keeping bake of the same look (chosen).** `LutBaker.bake(recipe, keepNeutrals = true)` bakes the
   look as usual, then for each LUT cell whose source colour is near neutral (OKLab chroma below 0.015, fading out
   by 0.06) it puts back the source's own a/b and keeps the look's lightness. Greys, white walls, paper and snow
   keep their colour; tone, contrast and the look's handling of every coloured surface stay exactly as designed.
   Presets turn it on with `FilterSettings.keepNeutrals`; the preview shader, the photo pass and the CPU twin all
   read the same bake (`LookLuts.atlas/grade(look, keepNeutrals)`), so preview and photo match. Golden hour is the
   one signature left warm on purpose: its name promises warm light (white +18.5 at 60%).

Results, every signature preset (probe and `PresetSignatureTest`):

| Signature | Grey chroma old -> new | White R-B old -> new |
|---|---|---|
| True tone 75% (Architecture) | 2.19 -> 0.00 | +14.5 -> 0.0 |
| Soft glow 35% (People) | 0.88 -> 0.00 | +7.9 -> 0.0 |
| Cool 60% (Snow & beach) | 2.34 -> 0.01 | -17.9 -> 0.0 |
| Night tungsten 40% (Night) | 1.40 -> 0.01 | -7.1 -> 0.0 |
| Vivid pop 50% (Landscape, macro) | 0.72 -> 0.00 | -4.9 -> 0.0 |
| Rich 50% (Motion) | 0.60 -> 0.00 | +3.2 -> 0.0 |
| Bright & airy 45% (Kids & pets) | 0.38 -> 0.00 | +0.1 -> 0.0 |

Skin, sky and foliage move within 0.5 (x100 OKLab) of the plain look. Grey-to-colour ramps show no step: the
largest step along 201-step ramps is the same with and without the lock (0.23-0.31 vs 0.23-0.34). On his six
photos the signatures stay 1.7 to 4.6 from Natural (Cool 2.37 -> 1.71, True tone 3.53 -> 3.27). Snow & beach and
Motion are now 1.09 apart on those indoor photos (2.00 before), because a cool white was most of what told Cool
apart there; on its own scenes Cool still deepens sky (+0.024 chroma) and sea. A stronger Cool (90%) would separate
them again but darkens deep skin by 0.058 L, so it stays at 60%.

After capture the signature is part of the saved JPEG; the editor cannot yet take it back to camera colours (no
camera copy is kept). Logged as its own item.

Check: `PresetSignatureTest.signaturesKeepGreysAndWhitesNeutral` (greys <= 2 chroma, white R-B within 6, Snow &
beach |a|,|b| <= 0.02; fails with the lock off: Portrait 3x white +7.9) and
`keepingNeutralsLeavesColoursToTheLook`. Before and after on his photos:
`/mnt/project-files/presetcam/gate-1.24.0/presets/whites_*.jpg` (camera photo | old | new).

## Snow & beach joins the outdoor family (supervisor, Dec 29)

The supervisor asked for Snow & beach to be at least 3 ΔE from the Motion family on its own scenes (snow,
beach, bright sky), or to merge. **Measured on the app's own Snow & beach scenes** (the samples Smart Auto's
scene probe tags as snow or beach: coast, lake, peak, plus dunes), mean OKLab ΔE x100 per photo:

| Scene | Cool 60% vs Rich 50% | Vivid pop 50% vs Rich 50% | Vivid pop 50% vs Natural |
|---|---|---|---|
| Coast (sea, sky, pale rock) | 1.05 | 2.92 | 2.18 |
| Dunes (sand, sky) | 1.08 | 3.91 | 2.34 |
| Peak | 0.69 | 3.65 | 2.19 |
| Lake | 1.54 | 2.24 | 2.46 |

**Root cause.** Cool and Rich both deepen shadows (-2.5 to -3.5 L on the dark third) and darken skies and sea,
and keeping neutrals (c2c59b4) removed Cool's blue whites, which were most of what told them apart. On a
snow or beach photo that shared darkening is also the wrong direction: the +2/3 EV is there to make a bright
scene bright, and Smart Auto already gives recognised snow and beach Bright & airy.

**Options.** (1) Cool at full strength: 2.0-2.7 from Motion, still under 3, and it darkens shadows by 4-6 L.
(2) Join Kids & pets on Bright & airy 45%: 3.2-6.2 from Motion, but it washes skies out (a sky of 89, 140,
216 goes to 110, 161, 225) and sea to pale cyan, which is not how a phone renders a beach. (3) Join Motion on
Rich 50%: same darkening as today. (4) **Join the outdoor family on Vivid pop 50%, Landscape's signature
(chosen).** Shadows open (+1 to +2 L), sky and sea stay deep and get clearer (sky 89, 140, 216 to 76, 143,
226; turquoise 51, 165, 178 to 47, 177, 196), sand keeps its colour, snow and white stay exactly white (greys
|a|,|b| <= 0.0001), highlight roll-off is the same as Rich's (slope 0.81 from 0.85 to 0.97). It is 2.2-3.9
from Motion on these scenes (mean 3.2) and 2.96 on a snow and beach chart (1.47 before). Snow & beach and
Landscape now differ only in capture (+2/3 EV against -1/3, JPEG against RAW + JPEG), which is the part a
snow or beach scene actually needs.

No real snow photo was available here. A snow field is mostly white, which every signature keeps neutral, so
no signature can be 3 ΔE apart on one; the colours around it (shaded snow, sky, people) are in the chart.

**Test.** `PresetSignatureTest.snowAndBeachKeepsBrightScenesOpenAndDiffersFromMotion`: on sky, sea, sand,
snow in shade and dark rocks, Snow & beach may not darken any group, and must be at least 2.75 from Motion.
On Cool 60% it fails (dark rocks -3.0 L, sky -0.2, 1.47 from Motion). Sheets:
`gate-1.24.0/presets/snow_beach_{coast,dunes,peak,lake}.jpg` (Natural, old, new, Motion).

## Shaded snow keeps its colour (image-quality expert, IQ24, Dec 29)

The image reviewer's bars for Snow & beach: shaded-snow chroma at most +15% over Natural, sunlit snow |a|, |b| at
most 2 (x100), clipped pixels at most +0.3 points over Natural; the supervisor added the share of sunlit snow above
250 in any channel against Natural at the same exposure.

**Cause.** Snow in shade is white lit by blue sky: OKLab L 0.72-0.84, chroma 0.036-0.065, hue about 255-260. The
neutral lock keeps colours below chroma 0.015 and fades to the full look by 0.06, so shaded snow sat in the fade
and took about 74% of Vivid pop's saturation. On a snow chart (sunlit snow with texture, shade tinted from
190/205/228 to 140/165/205, a red jacket, trees and sky) Snow & beach raised shaded-snow chroma by **+18.9%**
(Motion +10.2%). Sunlit snow was fine (a, b within 0.6) and no extra pixel clipped.

**Options.**
1. *Weaker look (Vivid pop 35-40%).* Shade +11 to +15%, but Snow & beach falls to 2.58-2.68 from Motion (bar 2.75),
   1.06 of sky colour instead of 1.09, and 0.55-0.83 from Landscape. Rejected: it fixes snow by weakening everything.
2. *Wider lock for every colour (up to chroma 0.09).* Also locks pale skin highlights and sand, so a look would
   grade the bright part of a face differently from the rest, and the beach goes flat. Rejected.
3. *Chosen: the lock widens only over bright blue whites.* `LutBaker.shadedWhite` is 1 for OKLab L above 0.82 (0 below
   0.66) and hue within 35° of 250° (0 beyond 70°). There the lock's low bound moves 0.015 -> 0.035 and its high
   bound 0.06 -> 0.105. Shaded snow, white walls in shade and the shaded side of clouds keep the colour the camera
   saw; warm hues (skin, sand), clear sky and sea (chroma above 0.105, or darker) keep the look in full. This is
   what the eye does: the blue in shade belongs to the light, not the surface.

**Result.**

| On the snow chart | Natural | Before | Now | Motion |
|---|---|---|---|---|
| Shaded-snow chroma vs input | 1.000 | 1.189 | **1.072** | 1.052 |
| Sunlit snow a, b (x100) | -0.13, -0.32 | -0.13, -0.32 | -0.13, -0.32 | -0.13, -0.32 |
| Sunlit snow above 250 (snow at 238-252) | 1.38% | 1.38% | 1.38% | 4.35% |
| Sunlit snow above 250 (snow at 244-254) | 40.45% | 40.45% | 40.45% | 63.38% |

Shade colours 205/215/235 to 150/172/210: +16.4% -> +5.1%. Sky and sea colours +9.3% before and after, sand +5.6%
before and after. On the four Snow & beach scenes it is 2.2 to 3.9 from Motion. Over a 17-level colour grid the
change touches 0.1-1.1% of colours in the 14 neutral-keeping presets, all bright (L 0.73-0.98), low-chroma
(0.033-0.084) and blue (hue 196-308), at most 1.8 ΔE; no warm colour and no colour above chroma 0.11 moves. Clipping
is the same as Natural (the look's tone already matches Natural's highlight roll-off). Bake only, no cost per pixel.

Check: `PresetSignatureTest.snowAndBeachLeavesShadedSnowItsColourAndKeepsTheSkyVivid`: shaded snow at most +12%
(old code +16.4%, fails), sky and sea at least +8% (a Vivid pop of 30-35% gives +5.7 to +6.6%, fails), so the
fix can't be a weaker look. Sheet: gate-1.24.0/presets/snow_beach_iq24_sheet.jpg (Natural | before | now | Motion, on
the snow chart and on brighter snow). No public-domain snow photo is in the project yet; the chart stands in until
one is added.

### Pale horizon sky keeps the look (supervisor condition on IQ24, Dec 29)

Pale horizon sky and haze have the same hue and chroma as shaded snow (lake band OKLab L 0.70-0.78,
chroma 0.041-0.052, hue 258; shaded snow L 0.72-0.84, chroma 0.036-0.064, hue 258), so a colour-only
LUT gives them the same gain. The first window (L from 0.66, high bound +0.045) took 11 points of the
look off the lake's horizon band and 7 off Landscape's valley. Spatial masks (sky segmentation) exist
only in the editor and would break the live preview, so the split uses the one cue left: lightness.
The window now starts at L 0.76 (full by 0.82) and the high bound widens by 0.02 only. A sweep of 16
settings picked this one as the lowest shaded-snow gain that keeps every horizon band within 2 points.

| Horizon band gain (sky pixels, chroma 0.04-0.10) | Before the lock | Wide lock (1ec510a) | Now |
|---|---|---|---|
| Coast, Snow & beach | 1.155 | 1.151 | 1.155 |
| Dunes, Snow & beach | 1.178 | 1.147 | 1.165 |
| Lake, Snow & beach | 1.254 | 1.142 | 1.241 |
| Valley, Landscape | 1.263 | 1.194 | 1.247 |
| Peak; his PRE-SHOT-14 (Landscape) | no band | no band | no band |
| Snow chart shaded snow | 1.188 | 1.073 | 1.124 (bar 1.15) |

Side effects over the 17-level grid in all 14 neutral-keeping presets: 0.0-0.4% of colours move more
than 0.5, max 1.56, all bright pale blue. Test: the IQ24 test also needs a pale horizon set (L 0.70-0.76,
chroma 0.045-0.075, hue 258) to gain at least 21% in Snow & beach and Landscape (now 22.8%, 1ec510a
17.1% fails, before 22.9%). Sheet: gate-1.24.0/presets/snow_beach_iq24_horizon_sheet.jpg.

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
| Outdoor colour | Landscape, Close-up / macro | Vivid pop 50% | 3.1 |
| Clean lines | Architecture 0.6x | True tone 75% | 3.1 |
| Bright snow and sand | Snow & beach | Cool 60% | 2.3 |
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

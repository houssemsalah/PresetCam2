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

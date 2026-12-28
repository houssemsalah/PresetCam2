# Texture lifts structure, not noise

## Problem
Dec 25 review rated Texture, Clarity, Sharpen and NR "barely visible" (4/10). The self-test's
pictures for these cases are 160 px tall strips of a 384 px chart, so pixel-scale detail can't be
seen there; the measures in the same run (DEV-072 82.9 to 148.7, DEV-083 88.1 to 148.7) show the
tools do act. Checked at 1:1 on his own 12 MP photo (PRE-SHOT-17, chair and curtain), the real
problem is the opposite: Texture +100 doubled the sensor noise and turned smooth shadow areas into
grain (gate-1.23.26/texture-before-after-1to1.png).

## Cause
Texture boosted everything finer than its blur (sigma 0.12% of the photo's long side, 4.9 px at
12 MP), which includes the pixel-to-pixel band where a phone photo's noise lives.

## Design
Texture works on a band, like a photo editor's Texture: the difference between a fine blur (30%
of Texture's sigma, 1.5 px at 12 MP, at least 0.6 px) and Texture's own blur. Sharpening keeps the
finest band. On the GPU the fine blur is a third channel of the existing blur passes (the blur
textures are now RGBA16F), so there is no extra pass.

## Results
TextureNoiseTest (synthetic 12 MP-scale patch, 8 levels of 2 to 12 px structure, 4 levels of
pixel noise): pixel noise at Texture +100 went from 2.72x to under 1.25x; structure is lifted over
1.4x; -100 keeps under 0.85 of it; 0 < 50 < 100.
Synthetic bands (CPU): structure +100 1.66x to 1.72x at 8 to 16 levels; small detail at 2 levels
only 1.19x (held back by the noise gate).
On his photo: the weave and curtain print get crisper, the shadow areas stay smooth.

## Still open
- Clarity +100 also lifts noise a little (it works per pixel against a smooth base).
- The self-test should show these tools at 1:1 on a real photo crop, not a downscaled chart.

## Checks
TextureNoiseTest (fails on the old code), DevelopSelfCheck cases textureUp and textureDown.

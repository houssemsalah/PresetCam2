# Eyes: clearer iris, not louder noise

Version 1.23.27. Second review of 1.23.26, should-fix 9 (Eyes default too weak at 40; at 100 it
raised the iris's pixel noise by half).

## Measured problem (face19_small, the eye opening)
| Amount | Mean change (levels) | Iris fine-noise ratio |
|---|---|---|
| 40 (old default) | 3.74 | x1.17 |
| 50 | 4.69 | x1.22 |
| 100 | 9.48 | x1.49 |

Clarity took its detail from the photo itself minus a blur, so single-pixel sensor noise was
lifted with the iris fibres.

## Fix
- The detail is taken from a lightly smoothed copy (box blur twice at eye width / 96, at least 1
  px) minus the wide blur: a band-pass that keeps the fibres (several pixels long) and leaves the
  pixel noise. Scale 48 also removed the fibres, so 96 was chosen.
- Strength EYE_CLARITY stays 1.3: 1.6 crushed the dark edge in eyeClarityNeverHalosOrGlows.
- The default goes from 40 to 55 so the effect shows on the first tap.

## Proof
| Amount | Mean change (levels) | Iris fine-noise ratio |
|---|---|---|
| 40 | 3.55 | x1.04 |
| 55 (new default) | 4.89 | x1.05 |
| 100 | 8.95 | x1.10 |

The new default changes the eyes 31% more than the old default, with a third of the old noise
gain. EyesKeepIrisNoiseTest (synthetic eye with 7 radial fibres and pixel noise) fails on 1.23.26
(noise x1.39 at 0.5) and passes now. Gate image: gate-1.23.27/eyes-1.23.27-orig-40-55-100.png.

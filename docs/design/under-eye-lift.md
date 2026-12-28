# Under-eye lift (Dark circles), 1.23.26

## Problem
Houssem: "Under eys dont zork", "Beauty under eye does not work well its a disaster".
The strict self-test case (a typical purple-brown circle planted under each eye of the sample
portrait, enlarged 4x like a phone photo) measured:

- Auto at the default 55: left circle 34% lifted, right 78%.
- Painted under both eyes: -5% and 7%, so painting under the eyes did nearly nothing.

## Root cause
Both paths lift the shadow toward one brightness for the whole face:

- Auto: the mean of a cheek patch 1.4 eye widths below both eyes. In a smile that patch sits
  on the cheek's shaded side for one eye (195 levels against 202 under the clean left eye), so the
  left circle was lifted toward a level it was already near.
- Painted: the mean of a wide ring around the paint, which takes in lashes, the iris and brows,
  so the reference is darker than the skin and the lift is close to nothing.

A dark circle is a local, low-frequency darkening relative to the skin right around it, and the
light on a face changes across it. One number for the whole face can't describe that.

## Design
`FaceTone.liftShadow(image, area, ring, detail, reach, strength, colour)`:

1. Brightness and colour at low frequency (`detail` blur), so pores and lines are untouched.
2. The skin the shadow should match is estimated at every pixel by normalised interpolation
   (masked blur at `reach`) of the ring: skin around the shadow, not the shadow itself, with
   lashes, brows, the iris and nostrils dropped by a brightness gate (they are far darker than
   skin). This follows the light across the face and works for two separate circles at once.
3. Where no ring is within `reach`, a second, wider interpolation fills in, so nothing jumps.
4. The interpolation runs at a reduced size (it is low frequency) and is upsampled, so the
   cost stays a few box blurs on a small plane.
5. Only darkening is lifted (expected minus actual, clamped at 0 and a maximum), and colour moves
   toward the expected colour, so a circle's purple or brown cast goes with it.

Auto builds the area from each eye (the hollow below it) and the ring from a band around the
hollow, without the eyes. Painted uses the paint as the area and a band around it as the ring.

## Checks
- UnderEyeCaseTest: real tool passes Auto and painted (each circle at least 55% lifted at the
  default, eyes and cheeks change under 2 levels); doing nothing, a faint lift and a lift that
  washes out the eyes all fail.
- PortraitToolsTest and the existing under-eye tests keep passing.
- Visual check of the tiles (clean, circles, after) on the sample.

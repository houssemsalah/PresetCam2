# Image-quality testing

PresetCam's own merges (Smart Photo, Night Stack, HDR Merge) are checked in two ways.

## 1. Automated regression tests (CI, every push)

`app/src/test/java/com/presetcam/domain/quality/ImageQualityRegressionTest.kt` runs the exact
merge code the app runs after a burst (`StackPipeline`) on synthetic scenes with known ground
truth, and fails the build when quality drops below a floor:

| Pipeline | What is pinned |
| --- | --- |
| Smart Photo (4 frames, hand shake) | noise at least 1.5x lower than one frame, PSNR at least 2 dB higher, fine detail kept (0.8 to 1.4 of the truth) |
| Night Stack (8 handheld, 16 tripod) | noise at least 1.8x lower, no extra crushed blacks, 16 tripod frames cleaner than 8 handheld |
| Moving subject (Smart and Night) | the subject comes from the reference only: no see-through subject, no double image |
| HDR Merge (-2 / 0 / +1 EV) | clipped highlights at least halved, no extra crushed shadows, no ghost of a subject that moved |

Metrics live in `domain/quality/ImageQuality.kt` (PSNR, residual noise, detail retention,
ghosting, clipping), so the on-device benchmark reports the same numbers.

## 2. Real photos on the S25 Ultra (yours to shoot)

Synthetic scenes cannot tell whether PresetCam beats Samsung Camera. Shoot each scene with
PresetCam and with Samsung Camera, same lens, same spot, phone on something steady unless the
row says handheld. Keep the originals and compare at 100% and at normal size.

| Scene | PresetCam preset | Look for |
| --- | --- | --- |
| Daylight street, foliage | Smart Photo | leaf and brick detail, no smeared texture |
| Indoor portrait, window light | Portrait natural, Daily | skin texture, hair edges, skin colour |
| Night street, handheld | Night Stack | noise, detail in shadows, lights not blown |
| Night scene on a tripod | Tripod night RAW | noise vs Samsung Night, DNG kept |
| Person walking at night | Night Stack | one sharp person, no ghost trail |
| Backlit window with a room | HDR Merge | window detail and room shadows both kept |
| Cars or people crossing a bright scene | HDR Merge | no double images |
| High ISO indoor (dim room) | Daily, Noise reduction Adaptive then High quality | skin, hair and fabric detail vs noise |
| The moon | Moon, on a tripod | crater detail; the sky going dark is expected |

Send the pairs (or the diagnostics extract plus the photos) for the next review.

## 3. On-phone benches (Settings > Camera lab)

The lab screen now has three benches. Each one writes a JSON report and a short Markdown
summary under the app's `probe` folder and has a Share button.

### Compare with another camera

Pick a PresetCam photo and a Samsung Camera photo of the same scene. The app crops both to the
same field of view, scales them to 2400 px wide and scores:

| Measure | Better when |
| --- | --- |
| Noise (flat areas) | lower |
| Detail (texture energy above noise) | higher |
| Detail to noise | higher |
| Clipped highlights %, crushed shadows % | lower |
| Tonal range (stops) | higher |
| White balance cast on neutral areas | closer to neutral |

Brightness and saturation are shown but not scored, because they are taste. When the two
photos differ in brightness by more than 20 levels, noise and detail are not scored, since a
brighter photo always shows more of both. A side-by-side 100% crop is saved with the report.

Shoot pairs at **12 MP on both apps** (Samsung's 50/200 MP modes change the processing), same
lens, same spot, a few seconds apart. Good pairs: daylight foliage, a portrait by a window,
a dim room, a night street, a backlit window.

### Noise reduction benchmark

Put the phone on a tripod facing a textured scene (books, fabric, a plant) in normal indoor
light. The bench locks focus and white balance, then shoots ISO 100, 640 and 3200 at the same
total exposure with every noise-reduction mode the camera offers, plus what PresetCam's
Adaptive mode picks. It reports, per ISO, the noise and how much detail each mode keeps, and
whether High quality beats Adaptive. It takes about a minute; do not touch the phone.

### Lens consistency

Point the phone at a plain, evenly lit wall or a grey card close enough to fill every lens's
frame. The bench opens each rear lens on its own, lets it settle exposure and white balance as
it would when you zoom, and compares the centre with the main lens. A lens more than 0.15 stop,
4% warmer or cooler, or 3% greener or more magenta than the main lens is flagged: that is the
jump you would see when zooming across it. Correction per lens comes once real measurements
show a gap worth fixing.

### Recent merges

Every Night, Smart and HDR merge now saves a report: how far frames moved (hand shake),
whether something moved inside the frame, what share of each frame was used and which frames
were left out. For a ghosting test, shoot Night Stack while someone walks across the frame and
open the newest report: the walker should be listed as motion and the photo should show one
sharp person.

## 4. Merge quality changes in 0.9.0

- **Motion rejection:** frames are compared by small patches instead of single pixels, so a
  grey subject on a grey background is caught, and the rejected area grows by a small margin to
  cover soft edges. On the synthetic test a mid-grey walker's trail dropped from worse than a
  single frame to about half of it.
- **Detail:** fine and medium detail are sharpened with coring, so noise-sized differences are
  left alone, and sharpening never goes past the neighbouring pixels' range: no dark rings
  around lights at night.
- **Shadows and highlights (Night):** shadows lift by area with an edge-aware base, so dark
  areas keep their local contrast and dark objects next to bright ones get no halo; lifted tones
  near white roll off instead of clipping.

What to shoot: Night Stack with someone in grey or dark clothes walking slowly across a plain
background, and a night street with bright lamps. Look for a trail behind the walker and rings
around the lamps.

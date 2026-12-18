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

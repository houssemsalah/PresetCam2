# editor-tools

# Photo editor Portrait tab (Settings > Editing > Photo editor)

Change = mean RGB difference 0..255 inside the face box / outside it. Reshape tools are measured against a face box grown by 40%.


## astronaut: 1 face(s), contours on first: true

- Smooth 55: change 1.59 / 0.00 (ok)
- Smooth 100: change 3.62 / 0.00 (ok)
- Acne 70: change 0.00 / 0.00 (FAIL face barely changed)
- Acne 100: change 0.00 / 0.00 (FAIL face barely changed)
- Skin tone 50: change 0.66 / 0.00 (ok)
- Skin tone 100: change 1.40 / 0.00 (ok)
- Redness 50: change 0.55 / 0.00 (ok)
- Redness 100: change 0.91 / 0.00 (ok)
- Dark circles 55: change 0.25 / 0.00 (ok)
- Dark circles 100: change 0.35 / 0.00 (ok)
- Whiten 45: change 0.05 / 0.00 (FAIL face barely changed)
- Whiten 100: change 0.11 / 0.00 (FAIL face barely changed)
- Eyes 40: change 0.02 / 0.00 (FAIL face barely changed)
- Eyes 100: change 0.06 / 0.00 (FAIL face barely changed)
- Eye size 30: change 0.08 / 0.00 (FAIL face barely changed)
- Eye size 100: change 0.27 / 0.00 (ok)
- Slim 35: change 0.79 / 0.00 (ok)
- Slim 100: change 2.06 / 0.00 (ok)
- Face light 40: change 5.57 / 0.01 (ok)
- Face light 100: change 13.72 / 0.02 (ok)
- Contour 35: change 0.62 / 0.00 (ok)
- Contour 100: change 1.85 / 0.00 (ok)
- Retouch 70: change 2.14 / 0.00 (ok)
- Retouch 100: change 3.03 / 0.00 (ok)
- Makeup 45: change 0.24 / 0.00 (ok)
- Makeup 100: change 0.55 / 0.00 (ok)
- Teeth fix 50: change 0.05 / 0.00 (FAIL face barely changed)
- Teeth fix 100: change 0.10 / 0.00 (FAIL face barely changed)
- Hair 50: change 0.02 / 0.00 (FAIL face barely changed)
- Hair 100: change 0.04 / 0.00 (FAIL face barely changed)
- Firm 40: change 0.27 / 0.00 (ok)
- Firm 100: change 0.71 / 0.00 (ok)
- Chin 45: change 1.13 / 0.00 (ok)
- Chin 100: change 2.36 / 0.00 (ok)
- Nose 35: change 0.07 / 0.00 (FAIL face barely changed)
- Nose 100: change 0.24 / 0.00 (ok)
- Volume 0: change 0.00 / 0.00 (FAIL not applied: No change)
- Volume 100: change 1.25 / 0.00 (ok)
- Head 0: change 0.00 / 0.00 (FAIL not applied: No change)
- Head 100: change 23.67 / 1.23 (FAIL changed outside the face)
- Relight 40: change 7.40 / 0.12 (ok)
- Relight 100: change 17.30 / 0.30 (ok)
- Body 40: change 0.00 / 0.00 (FAIL not applied: Paint over the part to slim)
- Body 100: change 0.00 / 0.00 (FAIL not applied: Paint over the part to slim)
- All Portrait tools at default: change 9.02 / 0.02; skipped: FACE_VOLUME (No change), HEAD_SIZE (No change), BODY_SLIM (Paint over the part to slim)

### Manual brush on astronaut (one cheek, then half erased)

- Smooth manual, painted: change 3.99 / 0.00 (ok)
- Smooth manual, half erased: change 1.41 / 0.00 (ok)
- Face light manual, painted: change 10.60 / 0.00 (ok)
- Face light manual, half erased: change 4.15 / 0.00 (ok)
- Slim manual, painted: change 3.50 / 0.00 (ok)
- Slim manual, half erased: change 1.00 / 0.00 (ok)

## chelsea: 0 face(s), contours on first: false


## coffee: 0 face(s), contours on first: false


## rocket: 0 face(s), contours on first: false


## artemis2-crew: 4 face(s), contours on first: true

- Smooth 55: change 1.58 / 0.03 (ok)
- Smooth 100: change 3.25 / 0.07 (ok)
- Acne 70: change 0.00 / 0.00 (FAIL face barely changed)
- Acne 100: change 0.00 / 0.00 (FAIL face barely changed)
- Skin tone 50: change 0.70 / 0.01 (ok)
- Skin tone 100: change 1.42 / 0.03 (ok)
- Redness 50: change 0.64 / 0.01 (ok)
- Redness 100: change 1.07 / 0.02 (ok)
- Dark circles 55: change 0.60 / 0.01 (ok)
- Dark circles 100: change 0.85 / 0.01 (ok)
- Whiten 45: change 0.00 / 0.00 (FAIL face barely changed)
- Whiten 100: change 0.00 / 0.00 (FAIL face barely changed)
- Eyes 40: change 0.02 / 0.00 (FAIL face barely changed)
- Eyes 100: change 0.05 / 0.00 (FAIL face barely changed)
- Eye size 30: change 0.09 / 0.00 (FAIL face barely changed)
- Eye size 100: change 0.26 / 0.01 (ok)
- Slim 35: change 1.38 / 0.07 (ok)
- Slim 100: change 2.86 / 0.15 (ok)
- Face light 40: change 5.39 / 0.13 (ok)
- Face light 100: change 13.22 / 0.32 (ok)
- Contour 35: change 0.45 / 0.01 (ok)
- Contour 100: change 1.33 / 0.03 (ok)
- Retouch 70: change 2.71 / 0.05 (ok)
- Retouch 100: change 3.87 / 0.07 (ok)
- Makeup 45: change 0.25 / 0.01 (ok)
- Makeup 100: change 0.57 / 0.01 (ok)
- Teeth fix 50: change 0.00 / 0.00 (FAIL not applied: No teeth showing)
- Teeth fix 100: change 0.00 / 0.00 (FAIL not applied: No teeth showing)
- Hair 50: change 0.16 / 0.03 (ok)
- Hair 100: change 0.32 / 0.05 (ok)
- Firm 40: change 0.64 / 0.03 (ok)
- Firm 100: change 1.40 / 0.07 (ok)
- Chin 45: change 1.86 / 0.08 (ok)
- Chin 100: change 2.94 / 0.14 (ok)
- Nose 35: change 0.21 / 0.01 (ok)
- Nose 100: change 0.57 / 0.02 (ok)
- Volume 0: change 0.00 / 0.00 (FAIL not applied: No change)
- Volume 100: change 1.92 / 0.09 (ok)
- Head 0: change 0.00 / 0.00 (FAIL not applied: No change)
- Head 100: change 27.67 / 2.10 (FAIL changed outside the face)
- Relight 40: change 5.28 / 0.16 (ok)
- Relight 100: change 12.83 / 0.40 (ok)
- Body 40: change 0.00 / 0.00 (FAIL not applied: Paint over the part to slim)
- Body 100: change 0.00 / 0.00 (FAIL not applied: Paint over the part to slim)
- All Portrait tools at default: change 8.68 / 0.37; skipped: TEETH_FIX (No teeth showing), FACE_VOLUME (No change), HEAD_SIZE (No change), BODY_SLIM (Paint over the part to slim)

### Manual brush on artemis2-crew (one cheek, then half erased)

- Smooth manual, painted: change 4.09 / 0.00 (ok)
- Smooth manual, half erased: change 1.71 / 0.00 (ok)
- Face light manual, painted: change 11.23 / 0.00 (ok)
- Face light manual, half erased: change 4.49 / 0.00 (ok)
- Slim manual, painted: change 4.33 / 0.00 (ok)
- Slim manual, half erased: change 1.60 / 0.00 (ok)

## wiseman-portrait: 1 face(s), contours on first: true

- Smooth 55: change 1.36 / 0.00 (ok)
- Smooth 100: change 2.82 / 0.00 (ok)
- Acne 70: change 0.00 / 0.00 (FAIL face barely changed)
- Acne 100: change 0.00 / 0.00 (FAIL face barely changed)
- Skin tone 50: change 1.13 / 0.00 (ok)
- Skin tone 100: change 2.38 / 0.00 (ok)
- Redness 50: change 0.77 / 0.00 (ok)
- Redness 100: change 1.31 / 0.00 (ok)
- Dark circles 55: change 0.19 / 0.00 (ok)
- Dark circles 100: change 0.27 / 0.00 (ok)
- Whiten 45: change 0.03 / 0.00 (FAIL face barely changed)
- Whiten 100: change 0.06 / 0.00 (FAIL face barely changed)
- Eyes 40: change 0.02 / 0.00 (FAIL face barely changed)
- Eyes 100: change 0.05 / 0.00 (FAIL face barely changed)
- Eye size 30: change 0.07 / 0.00 (FAIL face barely changed)
- Eye size 100: change 0.24 / 0.00 (ok)
- Slim 35: change 0.58 / 0.00 (ok)
- Slim 100: change 1.62 / 0.01 (ok)
- Face light 40: change 7.15 / 0.01 (ok)
- Face light 100: change 17.89 / 0.02 (ok)
- Contour 35: change 0.55 / 0.00 (ok)
- Contour 100: change 1.63 / 0.00 (ok)
- Retouch 70: change 2.54 / 0.00 (ok)
- Retouch 100: change 3.61 / 0.00 (ok)
- Makeup 45: change 0.26 / 0.00 (ok)
- Makeup 100: change 0.59 / 0.00 (ok)
- Teeth fix 50: change 0.02 / 0.00 (FAIL face barely changed)
- Teeth fix 100: change 0.04 / 0.00 (FAIL face barely changed)
- Hair 50: change 0.02 / 0.01 (FAIL face barely changed)
- Hair 100: change 0.05 / 0.01 (FAIL face barely changed)
- Firm 40: change 0.24 / 0.00 (ok)
- Firm 100: change 0.60 / 0.00 (ok)
- Chin 45: change 0.81 / 0.01 (ok)
- Chin 100: change 1.57 / 0.01 (ok)
- Nose 35: change 0.08 / 0.00 (FAIL face barely changed)
- Nose 100: change 0.25 / 0.00 (ok)
- Volume 0: change 0.00 / 0.00 (FAIL not applied: No change)
- Volume 100: change 0.80 / 0.00 (ok)
- Head 0: change 0.00 / 0.00 (FAIL not applied: No change)
- Head 100: change 22.95 / 0.77 (ok)
- Relight 40: change 7.05 / 0.09 (ok)
- Relight 100: change 17.03 / 0.23 (ok)
- Body 40: change 0.00 / 0.00 (FAIL not applied: Paint over the part to slim)
- Body 100: change 0.00 / 0.00 (FAIL not applied: Paint over the part to slim)
- All Portrait tools at default: change 9.64 / 0.03; skipped: FACE_VOLUME (No change), HEAD_SIZE (No change), BODY_SLIM (Paint over the part to slim)

### Manual brush on wiseman-portrait (one cheek, then half erased)

- Smooth manual, painted: change 2.27 / 0.00 (ok)
- Smooth manual, half erased: change 0.60 / 0.00 (ok)
- Face light manual, painted: change 13.90 / 0.00 (ok)
- Face light manual, half erased: change 5.44 / 0.00 (ok)
- Slim manual, painted: change 1.71 / 0.00 (ok)
- Slim manual, half erased: change 0.42 / 0.00 (ok)


### artemis2-crew-all-tools.jpg

![artemis2-crew-all-tools.jpg](artemis2-crew-all-tools.jpg)

### artemis2-crew-blemishes.jpg

![artemis2-crew-blemishes.jpg](artemis2-crew-blemishes.jpg)

### artemis2-crew-body_slim.jpg

![artemis2-crew-body_slim.jpg](artemis2-crew-body_slim.jpg)

### artemis2-crew-contour.jpg

![artemis2-crew-contour.jpg](artemis2-crew-contour.jpg)

### artemis2-crew-dark_circles.jpg

![artemis2-crew-dark_circles.jpg](artemis2-crew-dark_circles.jpg)

### artemis2-crew-double_chin.jpg

![artemis2-crew-double_chin.jpg](artemis2-crew-double_chin.jpg)

### artemis2-crew-eye_size.jpg

![artemis2-crew-eye_size.jpg](artemis2-crew-eye_size.jpg)

### artemis2-crew-eyes.jpg

![artemis2-crew-eyes.jpg](artemis2-crew-eyes.jpg)

### artemis2-crew-face_light.jpg

![artemis2-crew-face_light.jpg](artemis2-crew-face_light.jpg)

### artemis2-crew-face_volume.jpg

![artemis2-crew-face_volume.jpg](artemis2-crew-face_volume.jpg)

### artemis2-crew-firm.jpg

![artemis2-crew-firm.jpg](artemis2-crew-firm.jpg)

### artemis2-crew-hair.jpg

![artemis2-crew-hair.jpg](artemis2-crew-hair.jpg)

### artemis2-crew-head_size.jpg

![artemis2-crew-head_size.jpg](artemis2-crew-head_size.jpg)

### artemis2-crew-makeup.jpg

![artemis2-crew-makeup.jpg](artemis2-crew-makeup.jpg)

### artemis2-crew-manual-brush.jpg

![artemis2-crew-manual-brush.jpg](artemis2-crew-manual-brush.jpg)

### artemis2-crew-nose.jpg

![artemis2-crew-nose.jpg](artemis2-crew-nose.jpg)

### artemis2-crew-redness.jpg

![artemis2-crew-redness.jpg](artemis2-crew-redness.jpg)

### artemis2-crew-relight.jpg

![artemis2-crew-relight.jpg](artemis2-crew-relight.jpg)

### artemis2-crew-retouch.jpg

![artemis2-crew-retouch.jpg](artemis2-crew-retouch.jpg)

### artemis2-crew-skin_smooth.jpg

![artemis2-crew-skin_smooth.jpg](artemis2-crew-skin_smooth.jpg)

### artemis2-crew-skin_tone.jpg

![artemis2-crew-skin_tone.jpg](artemis2-crew-skin_tone.jpg)

### artemis2-crew-slim.jpg

![artemis2-crew-slim.jpg](artemis2-crew-slim.jpg)

### artemis2-crew-stack-face.jpg

![artemis2-crew-stack-face.jpg](artemis2-crew-stack-face.jpg)

### artemis2-crew-stack.jpg

![artemis2-crew-stack.jpg](artemis2-crew-stack.jpg)

### artemis2-crew-teeth.jpg

![artemis2-crew-teeth.jpg](artemis2-crew-teeth.jpg)

### artemis2-crew-teeth_fix.jpg

![artemis2-crew-teeth_fix.jpg](artemis2-crew-teeth_fix.jpg)

### astronaut-all-tools.jpg

![astronaut-all-tools.jpg](astronaut-all-tools.jpg)

### astronaut-blemishes.jpg

![astronaut-blemishes.jpg](astronaut-blemishes.jpg)

### astronaut-body_slim.jpg

![astronaut-body_slim.jpg](astronaut-body_slim.jpg)

### astronaut-contour.jpg

![astronaut-contour.jpg](astronaut-contour.jpg)

### astronaut-dark_circles.jpg

![astronaut-dark_circles.jpg](astronaut-dark_circles.jpg)

### astronaut-double_chin.jpg

![astronaut-double_chin.jpg](astronaut-double_chin.jpg)

### astronaut-eye_size.jpg

![astronaut-eye_size.jpg](astronaut-eye_size.jpg)

### astronaut-eyes.jpg

![astronaut-eyes.jpg](astronaut-eyes.jpg)

### astronaut-face_light.jpg

![astronaut-face_light.jpg](astronaut-face_light.jpg)

### astronaut-face_volume.jpg

![astronaut-face_volume.jpg](astronaut-face_volume.jpg)

### astronaut-firm.jpg

![astronaut-firm.jpg](astronaut-firm.jpg)

### astronaut-hair.jpg

![astronaut-hair.jpg](astronaut-hair.jpg)

### astronaut-head_size.jpg

![astronaut-head_size.jpg](astronaut-head_size.jpg)

### astronaut-makeup.jpg

![astronaut-makeup.jpg](astronaut-makeup.jpg)

### astronaut-manual-brush.jpg

![astronaut-manual-brush.jpg](astronaut-manual-brush.jpg)

### astronaut-nose.jpg

![astronaut-nose.jpg](astronaut-nose.jpg)

### astronaut-redness.jpg

![astronaut-redness.jpg](astronaut-redness.jpg)

### astronaut-relight.jpg

![astronaut-relight.jpg](astronaut-relight.jpg)

### astronaut-retouch.jpg

![astronaut-retouch.jpg](astronaut-retouch.jpg)

### astronaut-skin_smooth.jpg

![astronaut-skin_smooth.jpg](astronaut-skin_smooth.jpg)

### astronaut-skin_tone.jpg

![astronaut-skin_tone.jpg](astronaut-skin_tone.jpg)

### astronaut-slim.jpg

![astronaut-slim.jpg](astronaut-slim.jpg)

### astronaut-stack-face.jpg

![astronaut-stack-face.jpg](astronaut-stack-face.jpg)

### astronaut-stack.jpg

![astronaut-stack.jpg](astronaut-stack.jpg)

### astronaut-teeth.jpg

![astronaut-teeth.jpg](astronaut-teeth.jpg)

### astronaut-teeth_fix.jpg

![astronaut-teeth_fix.jpg](astronaut-teeth_fix.jpg)

### wiseman-portrait-all-tools.jpg

![wiseman-portrait-all-tools.jpg](wiseman-portrait-all-tools.jpg)

### wiseman-portrait-blemishes.jpg

![wiseman-portrait-blemishes.jpg](wiseman-portrait-blemishes.jpg)

### wiseman-portrait-body_slim.jpg

![wiseman-portrait-body_slim.jpg](wiseman-portrait-body_slim.jpg)

### wiseman-portrait-contour.jpg

![wiseman-portrait-contour.jpg](wiseman-portrait-contour.jpg)

### wiseman-portrait-dark_circles.jpg

![wiseman-portrait-dark_circles.jpg](wiseman-portrait-dark_circles.jpg)

### wiseman-portrait-double_chin.jpg

![wiseman-portrait-double_chin.jpg](wiseman-portrait-double_chin.jpg)

### wiseman-portrait-eye_size.jpg

![wiseman-portrait-eye_size.jpg](wiseman-portrait-eye_size.jpg)

### wiseman-portrait-eyes.jpg

![wiseman-portrait-eyes.jpg](wiseman-portrait-eyes.jpg)

### wiseman-portrait-face_light.jpg

![wiseman-portrait-face_light.jpg](wiseman-portrait-face_light.jpg)

### wiseman-portrait-face_volume.jpg

![wiseman-portrait-face_volume.jpg](wiseman-portrait-face_volume.jpg)

### wiseman-portrait-firm.jpg

![wiseman-portrait-firm.jpg](wiseman-portrait-firm.jpg)

### wiseman-portrait-hair.jpg

![wiseman-portrait-hair.jpg](wiseman-portrait-hair.jpg)

### wiseman-portrait-head_size.jpg

![wiseman-portrait-head_size.jpg](wiseman-portrait-head_size.jpg)

### wiseman-portrait-makeup.jpg

![wiseman-portrait-makeup.jpg](wiseman-portrait-makeup.jpg)

### wiseman-portrait-manual-brush.jpg

![wiseman-portrait-manual-brush.jpg](wiseman-portrait-manual-brush.jpg)

### wiseman-portrait-nose.jpg

![wiseman-portrait-nose.jpg](wiseman-portrait-nose.jpg)

### wiseman-portrait-redness.jpg

![wiseman-portrait-redness.jpg](wiseman-portrait-redness.jpg)

### wiseman-portrait-relight.jpg

![wiseman-portrait-relight.jpg](wiseman-portrait-relight.jpg)

### wiseman-portrait-retouch.jpg

![wiseman-portrait-retouch.jpg](wiseman-portrait-retouch.jpg)

### wiseman-portrait-skin_smooth.jpg

![wiseman-portrait-skin_smooth.jpg](wiseman-portrait-skin_smooth.jpg)

### wiseman-portrait-skin_tone.jpg

![wiseman-portrait-skin_tone.jpg](wiseman-portrait-skin_tone.jpg)

### wiseman-portrait-slim.jpg

![wiseman-portrait-slim.jpg](wiseman-portrait-slim.jpg)

### wiseman-portrait-stack-face.jpg

![wiseman-portrait-stack-face.jpg](wiseman-portrait-stack-face.jpg)

### wiseman-portrait-stack.jpg

![wiseman-portrait-stack.jpg](wiseman-portrait-stack.jpg)

### wiseman-portrait-teeth.jpg

![wiseman-portrait-teeth.jpg](wiseman-portrait-teeth.jpg)

### wiseman-portrait-teeth_fix.jpg

![wiseman-portrait-teeth_fix.jpg](wiseman-portrait-teeth_fix.jpg)


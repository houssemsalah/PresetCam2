# screens

# Screen tour on the emulator

- ok: Camera opens
Modes offered on this emulator: Beauty, Auto, Photo, Video, Pro, Pro video, Panorama
- capture-beauty: saved 1280×960 in 27837 ms. Message: No face found: saved without retouch
- ok: Mode Beauty
- FAIL: Mode Auto: IllegalStateException: Timed out after 30s waiting for photo saved
- FAIL: Mode Photo: IllegalStateException: Screenshot failed
- Note: the shutter was not found by the name 'Stop recording' while recording; tapped it by position
- ok: Mode Video
- capture-pro: saved 1280×960 in 17377 ms. Message: none
- ok: Mode Pro
- ok: Mode Pro video
- ok: Mode Panorama
- Photo: label not on screen, set directly
- Teal & orange: chip not reachable by swiping, set directly
- FAIL: Looks panel: StaleObjectException: null
- ok: Front camera
- ok: Live sensor info
- ok: Preset editor sheet
- ok: Settings pages
- FAIL: Camera Lab: IllegalStateException: 'Camera Lab' not found after scrolling
- capture-for-editor: saved 1280×960 in 7164 ms. Message: none
- Editor from the camera thumbnail: opened with 960x1280
- ok: Editor opens from the camera thumbnail
- ok: Editor opens from Settings
- Editor: artemis2-crew 1920x2400, faces found by the editor: 4
- ok: Editor loads a portrait
- ok: Portrait tab
- Smooth (Auto) slider to the right end: 100
- ok: Portrait tool Smooth
- Acne (Auto) slider to the right end: 100
- ok: Portrait tool Acne
- Skin tone (Auto) slider to the right end: 100
- ok: Portrait tool Skin tone
- Redness (Auto) slider to the right end: 100
- ok: Portrait tool Redness
- Dark circles (Auto) slider to the right end: 100
- ok: Portrait tool Dark circles
- Whiten (Auto) slider to the right end: 100
- ok: Portrait tool Whiten
- Eyes (Auto) slider to the right end: 100
- ok: Portrait tool Eyes
- Eye size (Auto) slider to the right end: 100
- ok: Portrait tool Eye size
- Slim (Auto) slider to the right end: 100
- ok: Portrait tool Slim
- Face light (Auto) slider to the right end: 100
- ok: Portrait tool Face light
- Contour (Auto) slider to the right end: 100
- ok: Portrait tool Contour
- Manual Smooth: strokes after one drag over the cheek: 1
- Manual Smooth: eraser strokes: 1
- Manual Smooth: Undo inside the tool leaves 1 stroke(s)
- ok: Portrait Manual brush and eraser (Smooth)
- ok: Light tab
- Light / Exposure: drag to the ends +5.00 -> +5.00, -5.00 -> -5.00; double tap reset to 0.00; slow 60 dp drag gave +0.27; reset again 0.00
- ok: Light slider Exposure
- Light / Contrast: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Contrast
- Light / Highlights: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Highlights
- Light / Shadows: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Shadows
- FAIL: Light slider Whites: IllegalStateException: No Whites slider in the panel
- FAIL: Light slider Blacks: IllegalStateException: No Blacks slider in the panel
- ok: Light sub-sliders appear under a used slider
- ok: Colour tab
- Colour / Temp: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Temp
- Colour / Tint: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Tint
- FAIL: Colour slider Vibrance: IllegalStateException: No Vibrance slider in the panel
- FAIL: Colour slider Saturation: IllegalStateException: No Saturation slider in the panel
- ok: Colour sub-sliders appear under a used slider
- ok: Effects tab
- Effects / Texture: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Effects slider Texture
- Effects / Clarity: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Effects slider Clarity
- Effects / Dehaze: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Effects slider Dehaze
- Effects / Vignette: drag to the ends +100 -> +100, -100 -> -100; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Effects slider Vignette
- Effects / Grain: drag to the ends 100 -> 100; double tap reset to 0; slow 60 dp drag gave 3; reset again 0
- ok: Effects slider Grain
- Vignette used: 3 of 6 sub-sliders show (Midpoint, Feather, Roundness, Highlights, Size, Roughness)
- ok: Effects sub-sliders appear under a used slider
- ok: Detail tab
- Detail / Sharpening: drag to the ends 150 -> 150; double tap reset to 0; slow 60 dp drag gave 4; reset again 0
- ok: Detail slider Sharpening
- Detail / Noise reduction: drag to the ends 100 -> 100; double tap reset to 0; slow 60 dp drag gave 3; reset again 0
- ok: Detail slider Noise reduction
- FAIL: Detail slider Colour noise: IllegalStateException: No Colour noise slider in the panel
- Sharpening used: 5 of 5 sub-sliders show (Radius, Detail, Masking, Detail, Detail)
- ok: Detail sub-sliders appear under a used slider
- Typed 1.25 into Exposure: slider now 1.25
- ok: Type a value: tap the Exposure value
- Effects Reset: Effects is default again: true
- ok: Group Reset button
- AI denoise without a model says: AI denoise needs a 63 MB download. It runs on the phone after that.; models sheet open: true
- Denoise model downloaded from the app in 18 s
- AI denoise preview took 169 s on the emulator's CPU; note: Kept the photo: the model changed colours or shapes too much
- ok: AI tab: download the denoise model and run it
- Compare mode now SIDE_BY_SIDE, against: Original
- ok: Compare: split, side by side, off
- Histogram shown: true; shadows clipped 0.08886272, highlights clipped 0.08665382
- Clipping view on: true, label shown: false
- ok: Histogram and clipping
- Long press on the photo shows: Original
- ok: Hold to compare (button and long press on the photo)
- History: 90 entries (Noise reduction 0, Sharpening 75, Exposure +1.25, Vignette -40, Grain 30, Reset Effects), at 89
- Saved a version, jumped to step 45, restored the version: settings back to 4 changed sliders; versions [Test version]
- ok: History and versions
- Detail patch while zoomed in: false
- Detail patch after zooming out: false
- ok: Pinch zoom and full-size detail
- Undo changed the photo: true; Redo brought it back: true
- ok: Editor undo and redo
- Before save: tools Smooth 100 Auto, Whiten 100 Auto, Eye size 100 Auto, Slim 100 Auto, Smooth 55 Manual; sliders Exposure +1.25, Shadows +30, Temp +30, Sharpening 75
- Save says: Saved a copy in Pictures/PresetCam. Your original is unchanged.
- ok: Editor save
- PresetCam offered for SEND of a photo: true
- Gallery Share to PresetCam: editor opened 512x512
- ok: Gallery Share to PresetCam
- PresetCam offered for EDIT of a photo: false
- Gallery Edit with PresetCam: editor opened 512x512
- ok: Gallery Edit with PresetCam

9 step(s) failed.


### 001-camera-photo.jpg

![001-camera-photo.jpg](001-camera-photo.jpg)

### 002-mode-beauty.jpg

![002-mode-beauty.jpg](002-mode-beauty.jpg)

### 003-capture-beauty-after.jpg

![003-capture-beauty-after.jpg](003-capture-beauty-after.jpg)

### 004-mode-auto.jpg

![004-mode-auto.jpg](004-mode-auto.jpg)

### 005-FAIL-mode-auto.jpg

![005-FAIL-mode-auto.jpg](005-FAIL-mode-auto.jpg)

### 006-mode-video.jpg

![006-mode-video.jpg](006-mode-video.jpg)

### 007-mode-video-recording.jpg

![007-mode-video-recording.jpg](007-mode-video-recording.jpg)

### 008-mode-video-stopped.jpg

![008-mode-video-stopped.jpg](008-mode-video-stopped.jpg)

### 009-mode-pro.jpg

![009-mode-pro.jpg](009-mode-pro.jpg)

### 010-capture-pro-after.jpg

![010-capture-pro-after.jpg](010-capture-pro-after.jpg)

### 011-mode-pro_video.jpg

![011-mode-pro_video.jpg](011-mode-pro_video.jpg)

### 012-mode-panorama.jpg

![012-mode-panorama.jpg](012-mode-panorama.jpg)

### 013-looks-open.jpg

![013-looks-open.jpg](013-looks-open.jpg)

### 014-look-warm_film.jpg

![014-look-warm_film.jpg](014-look-warm_film.jpg)

### 015-look-teal_orange.jpg

![015-look-teal_orange.jpg](015-look-teal_orange.jpg)

### 016-FAIL-looks-panel.jpg

![016-FAIL-looks-panel.jpg](016-FAIL-looks-panel.jpg)

### 017-front-camera.jpg

![017-front-camera.jpg](017-front-camera.jpg)

### 018-sensor-info.jpg

![018-sensor-info.jpg](018-sensor-info.jpg)

### 019-preset-editor-1.jpg

![019-preset-editor-1.jpg](019-preset-editor-1.jpg)

### 020-preset-editor-2.jpg

![020-preset-editor-2.jpg](020-preset-editor-2.jpg)

### 021-preset-editor-3.jpg

![021-preset-editor-3.jpg](021-preset-editor-3.jpg)

### 022-preset-editor-4.jpg

![022-preset-editor-4.jpg](022-preset-editor-4.jpg)

### 023-settings-01.jpg

![023-settings-01.jpg](023-settings-01.jpg)

### 024-settings-02.jpg

![024-settings-02.jpg](024-settings-02.jpg)

### 025-settings-03.jpg

![025-settings-03.jpg](025-settings-03.jpg)

### 026-settings-04.jpg

![026-settings-04.jpg](026-settings-04.jpg)

### 027-settings-05.jpg

![027-settings-05.jpg](027-settings-05.jpg)

### 028-settings-06.jpg

![028-settings-06.jpg](028-settings-06.jpg)

### 029-settings-07.jpg

![029-settings-07.jpg](029-settings-07.jpg)

### 030-settings-08.jpg

![030-settings-08.jpg](030-settings-08.jpg)

### 031-settings-09.jpg

![031-settings-09.jpg](031-settings-09.jpg)

### 032-settings-10.jpg

![032-settings-10.jpg](032-settings-10.jpg)

### 033-settings-11.jpg

![033-settings-11.jpg](033-settings-11.jpg)

### 034-settings-12.jpg

![034-settings-12.jpg](034-settings-12.jpg)

### 035-settings-13.jpg

![035-settings-13.jpg](035-settings-13.jpg)

### 036-settings-14.jpg

![036-settings-14.jpg](036-settings-14.jpg)

### 037-settings-15.jpg

![037-settings-15.jpg](037-settings-15.jpg)

### 038-settings-16.jpg

![038-settings-16.jpg](038-settings-16.jpg)

### 039-settings-17.jpg

![039-settings-17.jpg](039-settings-17.jpg)

### 040-settings-18.jpg

![040-settings-18.jpg](040-settings-18.jpg)

### 041-settings-19.jpg

![041-settings-19.jpg](041-settings-19.jpg)

### 042-settings-20.jpg

![042-settings-20.jpg](042-settings-20.jpg)

### 043-FAIL-camera-lab.jpg

![043-FAIL-camera-lab.jpg](043-FAIL-camera-lab.jpg)

### 044-capture-for-editor-after.jpg

![044-capture-for-editor-after.jpg](044-capture-for-editor-after.jpg)

### 045-editor-from-thumbnail.jpg

![045-editor-from-thumbnail.jpg](045-editor-from-thumbnail.jpg)

### 046-editor-intro.jpg

![046-editor-intro.jpg](046-editor-intro.jpg)

### 047-editor-loaded.jpg

![047-editor-loaded.jpg](047-editor-loaded.jpg)

### 048-editor-portrait-tab.jpg

![048-editor-portrait-tab.jpg](048-editor-portrait-tab.jpg)

### 049-editor-smooth.jpg

![049-editor-smooth.jpg](049-editor-smooth.jpg)

### 050-editor-smooth-end.jpg

![050-editor-smooth-end.jpg](050-editor-smooth-end.jpg)

### 051-editor-acne.jpg

![051-editor-acne.jpg](051-editor-acne.jpg)

### 052-editor-acne-end.jpg

![052-editor-acne-end.jpg](052-editor-acne-end.jpg)

### 053-editor-skin-tone.jpg

![053-editor-skin-tone.jpg](053-editor-skin-tone.jpg)

### 054-editor-skin-tone-end.jpg

![054-editor-skin-tone-end.jpg](054-editor-skin-tone-end.jpg)

### 055-editor-redness.jpg

![055-editor-redness.jpg](055-editor-redness.jpg)

### 056-editor-redness-end.jpg

![056-editor-redness-end.jpg](056-editor-redness-end.jpg)

### 057-editor-dark-circles.jpg

![057-editor-dark-circles.jpg](057-editor-dark-circles.jpg)

### 058-editor-dark-circles-end.jpg

![058-editor-dark-circles-end.jpg](058-editor-dark-circles-end.jpg)

### 059-editor-whiten.jpg

![059-editor-whiten.jpg](059-editor-whiten.jpg)

### 060-editor-whiten-end.jpg

![060-editor-whiten-end.jpg](060-editor-whiten-end.jpg)

### 061-editor-eyes.jpg

![061-editor-eyes.jpg](061-editor-eyes.jpg)

### 062-editor-eyes-end.jpg

![062-editor-eyes-end.jpg](062-editor-eyes-end.jpg)

### 063-editor-eye-size.jpg

![063-editor-eye-size.jpg](063-editor-eye-size.jpg)

### 064-editor-eye-size-end.jpg

![064-editor-eye-size-end.jpg](064-editor-eye-size-end.jpg)

### 065-editor-slim.jpg

![065-editor-slim.jpg](065-editor-slim.jpg)

### 066-editor-slim-end.jpg

![066-editor-slim-end.jpg](066-editor-slim-end.jpg)

### 067-editor-face-light.jpg

![067-editor-face-light.jpg](067-editor-face-light.jpg)

### 068-editor-face-light-end.jpg

![068-editor-face-light-end.jpg](068-editor-face-light-end.jpg)

### 069-editor-contour.jpg

![069-editor-contour.jpg](069-editor-contour.jpg)

### 070-editor-contour-end.jpg

![070-editor-contour-end.jpg](070-editor-contour-end.jpg)

### 071-editor-smooth-manual-empty.jpg

![071-editor-smooth-manual-empty.jpg](071-editor-smooth-manual-empty.jpg)

### 072-editor-smooth-manual-painted.jpg

![072-editor-smooth-manual-painted.jpg](072-editor-smooth-manual-painted.jpg)

### 073-editor-smooth-manual-erased.jpg

![073-editor-smooth-manual-erased.jpg](073-editor-smooth-manual-erased.jpg)

### 074-editor-light-tab.jpg

![074-editor-light-tab.jpg](074-editor-light-tab.jpg)

### 075-editor-slider-exposure-end.jpg

![075-editor-slider-exposure-end.jpg](075-editor-slider-exposure-end.jpg)

### 076-editor-slider-contrast-end.jpg

![076-editor-slider-contrast-end.jpg](076-editor-slider-contrast-end.jpg)

### 077-editor-slider-highlights-end.jpg

![077-editor-slider-highlights-end.jpg](077-editor-slider-highlights-end.jpg)

### 078-editor-slider-shadows-end.jpg

![078-editor-slider-shadows-end.jpg](078-editor-slider-shadows-end.jpg)

### 079-FAIL-light-slider-whites.jpg

![079-FAIL-light-slider-whites.jpg](079-FAIL-light-slider-whites.jpg)

### 080-FAIL-light-slider-blacks.jpg

![080-FAIL-light-slider-blacks.jpg](080-FAIL-light-slider-blacks.jpg)

### 081-editor-color-tab.jpg

![081-editor-color-tab.jpg](081-editor-color-tab.jpg)

### 082-editor-slider-temperature-end.jpg

![082-editor-slider-temperature-end.jpg](082-editor-slider-temperature-end.jpg)

### 083-editor-slider-tint-end.jpg

![083-editor-slider-tint-end.jpg](083-editor-slider-tint-end.jpg)

### 084-FAIL-colour-slider-vibrance.jpg

![084-FAIL-colour-slider-vibrance.jpg](084-FAIL-colour-slider-vibrance.jpg)

### 085-FAIL-colour-slider-saturation.jpg

![085-FAIL-colour-slider-saturation.jpg](085-FAIL-colour-slider-saturation.jpg)

### 086-editor-effects-tab.jpg

![086-editor-effects-tab.jpg](086-editor-effects-tab.jpg)

### 087-editor-slider-texture-end.jpg

![087-editor-slider-texture-end.jpg](087-editor-slider-texture-end.jpg)

### 088-editor-slider-clarity-end.jpg

![088-editor-slider-clarity-end.jpg](088-editor-slider-clarity-end.jpg)

### 089-editor-slider-dehaze-end.jpg

![089-editor-slider-dehaze-end.jpg](089-editor-slider-dehaze-end.jpg)

### 090-editor-slider-vignette-end.jpg

![090-editor-slider-vignette-end.jpg](090-editor-slider-vignette-end.jpg)

### 091-editor-slider-grain-end.jpg

![091-editor-slider-grain-end.jpg](091-editor-slider-grain-end.jpg)

### 092-editor-effects-children.jpg

![092-editor-effects-children.jpg](092-editor-effects-children.jpg)

### 093-editor-detail-tab.jpg

![093-editor-detail-tab.jpg](093-editor-detail-tab.jpg)

### 094-editor-slider-sharpening-end.jpg

![094-editor-slider-sharpening-end.jpg](094-editor-slider-sharpening-end.jpg)

### 095-editor-slider-noise_reduction-end.jpg

![095-editor-slider-noise_reduction-end.jpg](095-editor-slider-noise_reduction-end.jpg)

### 096-FAIL-detail-slider-colour-noise.jpg

![096-FAIL-detail-slider-colour-noise.jpg](096-FAIL-detail-slider-colour-noise.jpg)

### 097-editor-detail-children.jpg

![097-editor-detail-children.jpg](097-editor-detail-children.jpg)

### 098-editor-type-value.jpg

![098-editor-type-value.jpg](098-editor-type-value.jpg)

### 099-editor-ai-tab.jpg

![099-editor-ai-tab.jpg](099-editor-ai-tab.jpg)

### 100-editor-models-sheet.jpg

![100-editor-models-sheet.jpg](100-editor-models-sheet.jpg)

### 101-editor-model-downloading.jpg

![101-editor-model-downloading.jpg](101-editor-model-downloading.jpg)

### 102-editor-model-installed.jpg

![102-editor-model-installed.jpg](102-editor-model-installed.jpg)

### 103-editor-ai-denoise.jpg

![103-editor-ai-denoise.jpg](103-editor-ai-denoise.jpg)

### 104-editor-compare-split.jpg

![104-editor-compare-split.jpg](104-editor-compare-split.jpg)

### 105-editor-compare-split-dragged.jpg

![105-editor-compare-split-dragged.jpg](105-editor-compare-split-dragged.jpg)

### 106-editor-compare-side-by-side.jpg

![106-editor-compare-side-by-side.jpg](106-editor-compare-side-by-side.jpg)

### 107-editor-clipping-shown.jpg

![107-editor-clipping-shown.jpg](107-editor-clipping-shown.jpg)

### 108-editor-histogram-hidden.jpg

![108-editor-histogram-hidden.jpg](108-editor-histogram-hidden.jpg)

### 109-editor-hold-before.jpg

![109-editor-hold-before.jpg](109-editor-hold-before.jpg)

### 110-editor-longpress-before.jpg

![110-editor-longpress-before.jpg](110-editor-longpress-before.jpg)

### 111-editor-history.jpg

![111-editor-history.jpg](111-editor-history.jpg)

### 112-editor-history-jumped.jpg

![112-editor-history-jumped.jpg](112-editor-history-jumped.jpg)

### 113-editor-zoomed-detail.jpg

![113-editor-zoomed-detail.jpg](113-editor-zoomed-detail.jpg)

### 114-editor-undo.jpg

![114-editor-undo.jpg](114-editor-undo.jpg)

### 115-editor-saved.jpg

![115-editor-saved.jpg](115-editor-saved.jpg)

### 116-editor-from-send.jpg

![116-editor-from-send.jpg](116-editor-from-send.jpg)

### 117-editor-from-edit.jpg

![117-editor-from-edit.jpg](117-editor-from-edit.jpg)


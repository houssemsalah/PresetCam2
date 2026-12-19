# screens

# Screen tour on the emulator

- ok: Camera opens
Modes offered on this emulator: Beauty, Auto, Photo, Video, Pro, Pro video
- capture-beauty: saved 1280×960 in 13248 ms. Message: No face found: saved without retouch
- ok: Mode Beauty
- capture-auto: saved 1280×960 in 31001 ms. Message: none
- ok: Mode Auto
- capture-photo: saved 1280×960 in 12981 ms. Message: none
- ok: Mode Photo
- Note: the shutter was not found by the name 'Stop recording' while recording; tapped it by position
- ok: Mode Video
- capture-pro: saved 1280×960 in 12983 ms. Message: none
- ok: Mode Pro
- ok: Mode Pro video
- Teal & orange: chip not reachable by swiping, set directly
- FAIL: Looks panel: StaleObjectException: null
- FAIL: Front camera: IllegalStateException: Screenshot failed
- FAIL: Live sensor info: IllegalStateException: Not on screen: BySelector [DESC='\QShow live sensor info\E']
- FAIL: Preset editor sheet: IllegalStateException: Not on screen: BySelector [DESC='\QEdit preset\E']
- Note: PresetCam was not in front (com.google.android.apps.nexuslauncher); relaunched it
- ok: Settings pages
- ok: Camera Lab
- capture-for-editor: saved 1280×960 in 20180 ms. Message: none
- FAIL: Editor opens from the camera thumbnail: IllegalStateException: Screenshot failed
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
- FAIL: Portrait tool Eyes: IllegalStateException: No Eyes in the tool row
- FAIL: Portrait tool Eye size: IllegalStateException: No Eye size in the tool row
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
- Light / Exposure: drag to the ends +5.00 -> +4.62, -5.00 -> -4.62; double tap reset to 0.00; slow 60 dp drag gave +0.27; reset again 0.00
- ok: Light slider Exposure
- Light / Contrast: drag to the ends +100 -> +91, -100 -> -96; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Contrast
- Light / Highlights: drag to the ends +100 -> +88, -100 -> -89; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Highlights
- Light / Shadows: drag to the ends +100 -> +82, -100 -> -91; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Shadows
- Light / Whites: drag to the ends +100 -> +82, -100 -> -75; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Whites
- Light / Blacks: drag to the ends +100 -> +89, -100 -> -89; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Blacks
- ok: Light sub-sliders appear under a used slider
- ok: Colour tab
- FAIL: Colour slider Temp: IllegalStateException: No Temp slider in the panel
- Colour / Tint: drag to the ends +100 -> +89, -100 -> -89; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Tint
- Colour / Vibrance: drag to the ends +100 -> +84, -100 -> -91; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Vibrance
- Colour / Saturation: drag to the ends +100 -> +83, -100 -> -87; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Saturation
- ok: Colour sub-sliders appear under a used slider
- ok: Effects tab
- FAIL: Effects slider Texture: IllegalStateException: No Texture slider in the panel
- Effects / Clarity: drag to the ends +100 -> +82, -100 -> -89; double tap reset to -89; slow 60 dp drag gave -84; reset again 0 (FAIL double tap didn't reset)
- ok: Effects slider Clarity
- Effects / Dehaze: drag to the ends +100 -> +91, -100 -> 0; double tap reset to 0; slow 60 dp drag gave +5; reset again +5 (FAIL double tap didn't reset)
- ok: Effects slider Dehaze
- Effects / Vignette: drag to the ends +100 -> +82, -100 -> -2; double tap reset to 0; slow 60 dp drag gave +5; reset again +5 (FAIL double tap didn't reset)
- ok: Effects slider Vignette
- FAIL: Effects slider Grain: IllegalStateException: No Grain slider in the panel
- Vignette used: 3 of 6 sub-sliders show (Midpoint, Feather, Roundness, Highlights, Size, Roughness)
- ok: Effects sub-sliders appear under a used slider
- ok: Detail tab
- Detail / Sharpening: drag to the ends 150 -> 134; double tap reset to 0; slow 60 dp drag gave 4; reset again 4 (FAIL double tap didn't reset)
- ok: Detail slider Sharpening
- Detail / Noise reduction: drag to the ends 100 -> 83; double tap reset to 0; slow 60 dp drag gave 3; reset again 0
- ok: Detail slider Noise reduction
- FAIL: Detail slider Colour noise: IllegalStateException: No Colour noise slider in the panel
- Sharpening used: 4 of 5 sub-sliders show (Radius, Detail, Masking, Detail, Detail)
- ok: Detail sub-sliders appear under a used slider
- FAIL: Type a value: tap the Exposure value: IllegalStateException: No Exposure slider
- Effects Reset: Effects is default again: true
- ok: Group Reset button
- AI denoise without a model says: AI denoise needs a 82 MB download. It runs on the phone after that.; models sheet open: true
- Denoise model downloaded from the app in 26 s
- AI denoise preview took 1 s on the emulator's CPU; note: The model failed on this phone: Internal error: Cannot create interpreter: Didn't find op for builtin opcode 'PAD' version '5'. An older version of this builtin might be supported. Are you using an old TFLite binary with a newer model?

Registration failed.

- ok: AI tab: download the denoise model and run it
- Compare mode now SIDE_BY_SIDE, against: Original
- ok: Compare: split, side by side, off
- Histogram shown: true; shadows clipped 0.085911565, highlights clipped 0.09344415
- Clipping view on: true, label shown: false
- ok: Histogram and clipping
- Long press on the photo shows: no Before label
- ok: Hold to compare (button and long press on the photo)
- History: 89 entries (Noise reduction 3, Noise reduction 0, Sharpening 75, Vignette -40, Grain 30, Reset Effects), at 88
- Saved a version, jumped to step 44, restored the version: settings back to 4 changed sliders; versions [Test version]
- ok: History and versions
- Detail patch while zoomed in: false
- Detail patch after zooming out: false
- ok: Pinch zoom and full-size detail
- Undo changed the photo: true; Redo brought it back: true
- ok: Editor undo and redo
- Before save: tools Smooth 100 Auto, Whiten 100 Auto, Slim 100 Auto, Smooth 55 Manual; sliders Exposure +1.50, Shadows +30, Vibrance +30, Sharpening 75
- Save says: Saved a copy in Pictures/PresetCam. Your original is unchanged.
- ok: Editor save
- PresetCam offered for SEND of a photo: true
- Gallery Share to PresetCam: editor opened 512x512
- ok: Gallery Share to PresetCam
- PresetCam offered for EDIT of a photo: false
- Gallery Edit with PresetCam: editor opened 512x512
- ok: Gallery Edit with PresetCam

12 step(s) failed.


### 001-camera-photo.jpg

![001-camera-photo.jpg](001-camera-photo.jpg)

### 002-mode-beauty.jpg

![002-mode-beauty.jpg](002-mode-beauty.jpg)

### 003-capture-beauty-after.jpg

![003-capture-beauty-after.jpg](003-capture-beauty-after.jpg)

### 004-mode-auto.jpg

![004-mode-auto.jpg](004-mode-auto.jpg)

### 005-capture-auto-after.jpg

![005-capture-auto-after.jpg](005-capture-auto-after.jpg)

### 006-mode-photo.jpg

![006-mode-photo.jpg](006-mode-photo.jpg)

### 007-capture-photo-after.jpg

![007-capture-photo-after.jpg](007-capture-photo-after.jpg)

### 008-mode-video.jpg

![008-mode-video.jpg](008-mode-video.jpg)

### 009-mode-video-recording.jpg

![009-mode-video-recording.jpg](009-mode-video-recording.jpg)

### 010-mode-video-stopped.jpg

![010-mode-video-stopped.jpg](010-mode-video-stopped.jpg)

### 011-mode-pro.jpg

![011-mode-pro.jpg](011-mode-pro.jpg)

### 012-capture-pro-after.jpg

![012-capture-pro-after.jpg](012-capture-pro-after.jpg)

### 013-mode-pro_video.jpg

![013-mode-pro_video.jpg](013-mode-pro_video.jpg)

### 014-looks-open.jpg

![014-looks-open.jpg](014-looks-open.jpg)

### 015-look-warm_film.jpg

![015-look-warm_film.jpg](015-look-warm_film.jpg)

### 016-look-teal_orange.jpg

![016-look-teal_orange.jpg](016-look-teal_orange.jpg)

### 017-FAIL-looks-panel.jpg

![017-FAIL-looks-panel.jpg](017-FAIL-looks-panel.jpg)

### 018-FAIL-live-sensor-info.jpg

![018-FAIL-live-sensor-info.jpg](018-FAIL-live-sensor-info.jpg)

### 019-FAIL-preset-editor-sheet.jpg

![019-FAIL-preset-editor-sheet.jpg](019-FAIL-preset-editor-sheet.jpg)

### 020-settings-01.jpg

![020-settings-01.jpg](020-settings-01.jpg)

### 021-settings-02.jpg

![021-settings-02.jpg](021-settings-02.jpg)

### 022-settings-03.jpg

![022-settings-03.jpg](022-settings-03.jpg)

### 023-settings-04.jpg

![023-settings-04.jpg](023-settings-04.jpg)

### 024-settings-05.jpg

![024-settings-05.jpg](024-settings-05.jpg)

### 025-settings-06.jpg

![025-settings-06.jpg](025-settings-06.jpg)

### 026-settings-07.jpg

![026-settings-07.jpg](026-settings-07.jpg)

### 027-settings-08.jpg

![027-settings-08.jpg](027-settings-08.jpg)

### 028-settings-09.jpg

![028-settings-09.jpg](028-settings-09.jpg)

### 029-settings-10.jpg

![029-settings-10.jpg](029-settings-10.jpg)

### 030-settings-11.jpg

![030-settings-11.jpg](030-settings-11.jpg)

### 031-settings-12.jpg

![031-settings-12.jpg](031-settings-12.jpg)

### 032-settings-13.jpg

![032-settings-13.jpg](032-settings-13.jpg)

### 033-settings-14.jpg

![033-settings-14.jpg](033-settings-14.jpg)

### 034-settings-15.jpg

![034-settings-15.jpg](034-settings-15.jpg)

### 035-settings-16.jpg

![035-settings-16.jpg](035-settings-16.jpg)

### 036-settings-17.jpg

![036-settings-17.jpg](036-settings-17.jpg)

### 037-settings-18.jpg

![037-settings-18.jpg](037-settings-18.jpg)

### 038-settings-19.jpg

![038-settings-19.jpg](038-settings-19.jpg)

### 039-settings-20.jpg

![039-settings-20.jpg](039-settings-20.jpg)

### 040-lab-start.jpg

![040-lab-start.jpg](040-lab-start.jpg)

### 041-lab-01.jpg

![041-lab-01.jpg](041-lab-01.jpg)

### 042-lab-02.jpg

![042-lab-02.jpg](042-lab-02.jpg)

### 043-lab-03.jpg

![043-lab-03.jpg](043-lab-03.jpg)

### 044-lab-04.jpg

![044-lab-04.jpg](044-lab-04.jpg)

### 045-lab-05.jpg

![045-lab-05.jpg](045-lab-05.jpg)

### 046-lab-06.jpg

![046-lab-06.jpg](046-lab-06.jpg)

### 047-lab-07.jpg

![047-lab-07.jpg](047-lab-07.jpg)

### 048-lab-08.jpg

![048-lab-08.jpg](048-lab-08.jpg)

### 049-capture-for-editor-after.jpg

![049-capture-for-editor-after.jpg](049-capture-for-editor-after.jpg)

### 050-FAIL-editor-opens-from-the-camera-thumbnail.jpg

![050-FAIL-editor-opens-from-the-camera-thumbnail.jpg](050-FAIL-editor-opens-from-the-camera-thumbnail.jpg)

### 051-editor-intro.jpg

![051-editor-intro.jpg](051-editor-intro.jpg)

### 052-editor-loaded.jpg

![052-editor-loaded.jpg](052-editor-loaded.jpg)

### 053-editor-portrait-tab.jpg

![053-editor-portrait-tab.jpg](053-editor-portrait-tab.jpg)

### 054-editor-smooth.jpg

![054-editor-smooth.jpg](054-editor-smooth.jpg)

### 055-editor-smooth-end.jpg

![055-editor-smooth-end.jpg](055-editor-smooth-end.jpg)

### 056-editor-acne.jpg

![056-editor-acne.jpg](056-editor-acne.jpg)

### 057-editor-acne-end.jpg

![057-editor-acne-end.jpg](057-editor-acne-end.jpg)

### 058-editor-skin-tone.jpg

![058-editor-skin-tone.jpg](058-editor-skin-tone.jpg)

### 059-editor-skin-tone-end.jpg

![059-editor-skin-tone-end.jpg](059-editor-skin-tone-end.jpg)

### 060-editor-redness.jpg

![060-editor-redness.jpg](060-editor-redness.jpg)

### 061-editor-redness-end.jpg

![061-editor-redness-end.jpg](061-editor-redness-end.jpg)

### 062-editor-dark-circles.jpg

![062-editor-dark-circles.jpg](062-editor-dark-circles.jpg)

### 063-editor-dark-circles-end.jpg

![063-editor-dark-circles-end.jpg](063-editor-dark-circles-end.jpg)

### 064-editor-whiten.jpg

![064-editor-whiten.jpg](064-editor-whiten.jpg)

### 065-editor-whiten-end.jpg

![065-editor-whiten-end.jpg](065-editor-whiten-end.jpg)

### 066-FAIL-portrait-tool-eyes.jpg

![066-FAIL-portrait-tool-eyes.jpg](066-FAIL-portrait-tool-eyes.jpg)

### 067-FAIL-portrait-tool-eye-size.jpg

![067-FAIL-portrait-tool-eye-size.jpg](067-FAIL-portrait-tool-eye-size.jpg)

### 068-editor-slim.jpg

![068-editor-slim.jpg](068-editor-slim.jpg)

### 069-editor-slim-end.jpg

![069-editor-slim-end.jpg](069-editor-slim-end.jpg)

### 070-editor-face-light.jpg

![070-editor-face-light.jpg](070-editor-face-light.jpg)

### 071-editor-face-light-end.jpg

![071-editor-face-light-end.jpg](071-editor-face-light-end.jpg)

### 072-editor-contour.jpg

![072-editor-contour.jpg](072-editor-contour.jpg)

### 073-editor-contour-end.jpg

![073-editor-contour-end.jpg](073-editor-contour-end.jpg)

### 074-editor-smooth-manual-empty.jpg

![074-editor-smooth-manual-empty.jpg](074-editor-smooth-manual-empty.jpg)

### 075-editor-smooth-manual-painted.jpg

![075-editor-smooth-manual-painted.jpg](075-editor-smooth-manual-painted.jpg)

### 076-editor-smooth-manual-erased.jpg

![076-editor-smooth-manual-erased.jpg](076-editor-smooth-manual-erased.jpg)

### 077-editor-light-tab.jpg

![077-editor-light-tab.jpg](077-editor-light-tab.jpg)

### 078-editor-slider-exposure-end.jpg

![078-editor-slider-exposure-end.jpg](078-editor-slider-exposure-end.jpg)

### 079-editor-slider-contrast-end.jpg

![079-editor-slider-contrast-end.jpg](079-editor-slider-contrast-end.jpg)

### 080-editor-slider-highlights-end.jpg

![080-editor-slider-highlights-end.jpg](080-editor-slider-highlights-end.jpg)

### 081-editor-slider-shadows-end.jpg

![081-editor-slider-shadows-end.jpg](081-editor-slider-shadows-end.jpg)

### 082-editor-slider-whites-end.jpg

![082-editor-slider-whites-end.jpg](082-editor-slider-whites-end.jpg)

### 083-editor-slider-blacks-end.jpg

![083-editor-slider-blacks-end.jpg](083-editor-slider-blacks-end.jpg)

### 084-editor-color-tab.jpg

![084-editor-color-tab.jpg](084-editor-color-tab.jpg)

### 085-FAIL-colour-slider-temp.jpg

![085-FAIL-colour-slider-temp.jpg](085-FAIL-colour-slider-temp.jpg)

### 086-editor-slider-tint-end.jpg

![086-editor-slider-tint-end.jpg](086-editor-slider-tint-end.jpg)

### 087-editor-slider-vibrance-end.jpg

![087-editor-slider-vibrance-end.jpg](087-editor-slider-vibrance-end.jpg)

### 088-editor-slider-saturation-end.jpg

![088-editor-slider-saturation-end.jpg](088-editor-slider-saturation-end.jpg)

### 089-editor-effects-tab.jpg

![089-editor-effects-tab.jpg](089-editor-effects-tab.jpg)

### 090-FAIL-effects-slider-texture.jpg

![090-FAIL-effects-slider-texture.jpg](090-FAIL-effects-slider-texture.jpg)

### 091-editor-slider-clarity-end.jpg

![091-editor-slider-clarity-end.jpg](091-editor-slider-clarity-end.jpg)

### 092-editor-slider-clarity-reset-failed.jpg

![092-editor-slider-clarity-reset-failed.jpg](092-editor-slider-clarity-reset-failed.jpg)

### 093-editor-slider-dehaze-end.jpg

![093-editor-slider-dehaze-end.jpg](093-editor-slider-dehaze-end.jpg)

### 094-editor-slider-dehaze-reset-failed.jpg

![094-editor-slider-dehaze-reset-failed.jpg](094-editor-slider-dehaze-reset-failed.jpg)

### 095-editor-slider-vignette-end.jpg

![095-editor-slider-vignette-end.jpg](095-editor-slider-vignette-end.jpg)

### 096-editor-slider-vignette-reset-failed.jpg

![096-editor-slider-vignette-reset-failed.jpg](096-editor-slider-vignette-reset-failed.jpg)

### 097-FAIL-effects-slider-grain.jpg

![097-FAIL-effects-slider-grain.jpg](097-FAIL-effects-slider-grain.jpg)

### 098-editor-effects-children.jpg

![098-editor-effects-children.jpg](098-editor-effects-children.jpg)

### 099-editor-detail-tab.jpg

![099-editor-detail-tab.jpg](099-editor-detail-tab.jpg)

### 100-editor-slider-sharpening-end.jpg

![100-editor-slider-sharpening-end.jpg](100-editor-slider-sharpening-end.jpg)

### 101-editor-slider-sharpening-reset-failed.jpg

![101-editor-slider-sharpening-reset-failed.jpg](101-editor-slider-sharpening-reset-failed.jpg)

### 102-editor-slider-noise_reduction-end.jpg

![102-editor-slider-noise_reduction-end.jpg](102-editor-slider-noise_reduction-end.jpg)

### 103-FAIL-detail-slider-colour-noise.jpg

![103-FAIL-detail-slider-colour-noise.jpg](103-FAIL-detail-slider-colour-noise.jpg)

### 104-editor-detail-children.jpg

![104-editor-detail-children.jpg](104-editor-detail-children.jpg)

### 105-FAIL-type-a-value-tap-the-exposure-value.jpg

![105-FAIL-type-a-value-tap-the-exposure-value.jpg](105-FAIL-type-a-value-tap-the-exposure-value.jpg)

### 106-editor-ai-tab.jpg

![106-editor-ai-tab.jpg](106-editor-ai-tab.jpg)

### 107-editor-models-sheet.jpg

![107-editor-models-sheet.jpg](107-editor-models-sheet.jpg)

### 108-editor-model-downloading.jpg

![108-editor-model-downloading.jpg](108-editor-model-downloading.jpg)

### 109-editor-model-installed.jpg

![109-editor-model-installed.jpg](109-editor-model-installed.jpg)

### 110-editor-ai-denoise.jpg

![110-editor-ai-denoise.jpg](110-editor-ai-denoise.jpg)

### 111-editor-compare-split.jpg

![111-editor-compare-split.jpg](111-editor-compare-split.jpg)

### 112-editor-compare-split-dragged.jpg

![112-editor-compare-split-dragged.jpg](112-editor-compare-split-dragged.jpg)

### 113-editor-compare-side-by-side.jpg

![113-editor-compare-side-by-side.jpg](113-editor-compare-side-by-side.jpg)

### 114-editor-clipping-shown.jpg

![114-editor-clipping-shown.jpg](114-editor-clipping-shown.jpg)

### 115-editor-histogram-hidden.jpg

![115-editor-histogram-hidden.jpg](115-editor-histogram-hidden.jpg)

### 116-editor-hold-before.jpg

![116-editor-hold-before.jpg](116-editor-hold-before.jpg)

### 117-editor-longpress-before.jpg

![117-editor-longpress-before.jpg](117-editor-longpress-before.jpg)

### 118-editor-history.jpg

![118-editor-history.jpg](118-editor-history.jpg)

### 119-editor-history-jumped.jpg

![119-editor-history-jumped.jpg](119-editor-history-jumped.jpg)

### 120-editor-zoomed-detail.jpg

![120-editor-zoomed-detail.jpg](120-editor-zoomed-detail.jpg)

### 121-editor-undo.jpg

![121-editor-undo.jpg](121-editor-undo.jpg)

### 122-editor-saved.jpg

![122-editor-saved.jpg](122-editor-saved.jpg)

### 123-editor-from-send.jpg

![123-editor-from-send.jpg](123-editor-from-send.jpg)

### 124-editor-from-edit.jpg

![124-editor-from-edit.jpg](124-editor-from-edit.jpg)


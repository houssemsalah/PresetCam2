# screens

# Screen tour on the emulator

- ok: Camera opens
Modes offered on this emulator: Beauty, Auto, Photo, Video, Pro, Pro video
- capture-beauty: saved 1280×960 in 16229 ms. Message: No face found: saved without retouch
- ok: Mode Beauty
- FAIL: Mode Auto: IllegalStateException: Timed out after 30s waiting for photo saved
- FAIL: Mode Photo: IllegalStateException: Screenshot failed
- Note: the shutter was not found by the name 'Stop recording' while recording; tapped it by position
- ok: Mode Video
- capture-pro: saved 1280×960 in 11773 ms. Message: none
- ok: Mode Pro
- ok: Mode Pro video
- Teal & orange: chip not reachable by swiping, set directly
- FAIL: Looks panel: StaleObjectException: null
- FAIL: Front camera: IllegalStateException: Not on screen: BySelector [DESC='\QSwitch to back camera\E']
- FAIL: Live sensor info: IllegalStateException: Not on screen: BySelector [DESC='\QShow live sensor info\E']
- FAIL: Preset editor sheet: IllegalStateException: Not on screen: BySelector [DESC='\QEdit preset\E']
- Note: PresetCam was not in front (com.google.android.apps.nexuslauncher); relaunched it
- ok: Settings pages
- ok: Camera Lab
- capture-for-editor: saved 1280×960 in 19322 ms. Message: none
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
- FAIL: Light slider Exposure: StaleObjectException: null
- FAIL: Light slider Contrast: StaleObjectException: null
- FAIL: Light slider Highlights: StaleObjectException: null
- FAIL: Light slider Shadows: StaleObjectException: null
- Light / Whites: drag to the ends +100 -> +94, -100 -> +2; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Whites
- Light / Blacks: drag to the ends +100 -> +96, -100 -> -2; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Light slider Blacks
- ok: Light sub-sliders appear under a used slider
- ok: Colour tab
- Colour / Temp: drag to the ends +100 -> +99, -100 -> +3; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Temp
- Colour / Tint: drag to the ends +100 -> +92, -100 -> -6; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Tint
- Colour / Vibrance: drag to the ends +100 -> +99, -100 -> 0; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Vibrance
- Colour / Saturation: drag to the ends +100 -> +99, -100 -> +3; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Colour slider Saturation
- ok: Colour sub-sliders appear under a used slider
- ok: Effects tab
- FAIL: Effects slider Texture: IllegalStateException: No Texture slider in the panel
- Effects / Clarity: drag to the ends +100 -> +94, -100 -> -4; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Effects slider Clarity
- Effects / Dehaze: drag to the ends +100 -> +98, -100 -> 0; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Effects slider Dehaze
- Effects / Vignette: drag to the ends +100 -> +96, -100 -> +5; double tap reset to 0; slow 60 dp drag gave +5; reset again 0
- ok: Effects slider Vignette
- Effects / Grain: drag to the ends 100 -> 96; double tap reset to 0; slow 60 dp drag gave 3; reset again 0
- ok: Effects slider Grain
- Vignette used: 3 of 6 sub-sliders show (Midpoint, Feather, Roundness, Highlights, Size, Roughness)
- ok: Effects sub-sliders appear under a used slider
- ok: Detail tab
- FAIL: Detail slider Sharpening: IllegalStateException: No Sharpening slider in the panel
- Detail / Noise reduction: drag to the ends 100 -> 96; double tap reset to 96; slow 60 dp drag gave 96; reset again 96 (FAIL double tap didn't reset)
- ok: Detail slider Noise reduction
- Detail / Colour noise: drag to the ends 100 -> 96; double tap reset to 96; slow 60 dp drag gave 96; reset again 96 (FAIL double tap didn't reset)
- ok: Detail slider Colour noise
- Sharpening used: 3 of 5 sub-sliders show (Radius, Detail, Masking, Detail, Detail)
- ok: Detail sub-sliders appear under a used slider
- FAIL: Type a value: tap the Exposure value: IllegalStateException: No Exposure slider
- Effects Reset: Effects is default again: true
- ok: Group Reset button
- AI denoise without a model says: null; models sheet open: false
- AI denoise preview took 1 s on the emulator's CPU; note: null
- ok: AI tab: download the denoise model and run it
- Compare mode now SIDE_BY_SIDE, against: Original
- ok: Compare: split, side by side, off
- Histogram shown: true; shadows clipped 0.114220254, highlights clipped 0.0014210236
- Clipping view on: true, label shown: false
- ok: Histogram and clipping
- Long press on the photo shows: Original
- ok: Hold to compare (button and long press on the photo)
- History: 63 entries (Noise reduction 96, Colour noise 96, Sharpening 75, Vignette -40, Grain 30, Reset Effects), at 62
- Saved a version, jumped to step 31, restored the version: settings back to 5 changed sliders; versions [Test version]
- ok: History and versions
- Detail patch while zoomed in: false
- Detail patch after zooming out: false
- ok: Pinch zoom and full-size detail
- Undo changed the photo: true; Redo brought it back: true
- ok: Editor undo and redo
- Before save: tools Smooth 100 Auto, Whiten 100 Auto, Slim 100 Auto, Smooth 55 Manual; sliders Temp +30, Vibrance +30, Sharpening 75, Noise reduction 96, Colour noise 96
- Save says: Saved a copy in Pictures/PresetCam. Your original is unchanged.
- ok: Editor save
- PresetCam offered for SEND of a photo: true
- Gallery Share to PresetCam: editor opened 512x512
- ok: Gallery Share to PresetCam
- PresetCam offered for EDIT of a photo: false
- Gallery Edit with PresetCam: editor opened 512x512
- ok: Gallery Edit with PresetCam

16 step(s) failed.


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

### 012-looks-open.jpg

![012-looks-open.jpg](012-looks-open.jpg)

### 013-look-warm_film.jpg

![013-look-warm_film.jpg](013-look-warm_film.jpg)

### 014-look-teal_orange.jpg

![014-look-teal_orange.jpg](014-look-teal_orange.jpg)

### 015-FAIL-looks-panel.jpg

![015-FAIL-looks-panel.jpg](015-FAIL-looks-panel.jpg)

### 016-front-camera.jpg

![016-front-camera.jpg](016-front-camera.jpg)

### 017-FAIL-front-camera.jpg

![017-FAIL-front-camera.jpg](017-FAIL-front-camera.jpg)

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

### 078-FAIL-light-slider-exposure.jpg

![078-FAIL-light-slider-exposure.jpg](078-FAIL-light-slider-exposure.jpg)

### 079-FAIL-light-slider-contrast.jpg

![079-FAIL-light-slider-contrast.jpg](079-FAIL-light-slider-contrast.jpg)

### 080-FAIL-light-slider-highlights.jpg

![080-FAIL-light-slider-highlights.jpg](080-FAIL-light-slider-highlights.jpg)

### 081-FAIL-light-slider-shadows.jpg

![081-FAIL-light-slider-shadows.jpg](081-FAIL-light-slider-shadows.jpg)

### 082-editor-slider-whites-end.jpg

![082-editor-slider-whites-end.jpg](082-editor-slider-whites-end.jpg)

### 083-editor-slider-blacks-end.jpg

![083-editor-slider-blacks-end.jpg](083-editor-slider-blacks-end.jpg)

### 084-editor-color-tab.jpg

![084-editor-color-tab.jpg](084-editor-color-tab.jpg)

### 085-editor-slider-temperature-end.jpg

![085-editor-slider-temperature-end.jpg](085-editor-slider-temperature-end.jpg)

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

### 092-editor-slider-dehaze-end.jpg

![092-editor-slider-dehaze-end.jpg](092-editor-slider-dehaze-end.jpg)

### 093-editor-slider-vignette-end.jpg

![093-editor-slider-vignette-end.jpg](093-editor-slider-vignette-end.jpg)

### 094-editor-slider-grain-end.jpg

![094-editor-slider-grain-end.jpg](094-editor-slider-grain-end.jpg)

### 095-editor-effects-children.jpg

![095-editor-effects-children.jpg](095-editor-effects-children.jpg)

### 096-editor-detail-tab.jpg

![096-editor-detail-tab.jpg](096-editor-detail-tab.jpg)

### 097-FAIL-detail-slider-sharpening.jpg

![097-FAIL-detail-slider-sharpening.jpg](097-FAIL-detail-slider-sharpening.jpg)

### 098-editor-slider-noise_reduction-end.jpg

![098-editor-slider-noise_reduction-end.jpg](098-editor-slider-noise_reduction-end.jpg)

### 099-editor-slider-color_noise-end.jpg

![099-editor-slider-color_noise-end.jpg](099-editor-slider-color_noise-end.jpg)

### 100-editor-detail-children.jpg

![100-editor-detail-children.jpg](100-editor-detail-children.jpg)

### 101-FAIL-type-a-value-tap-the-exposure-value.jpg

![101-FAIL-type-a-value-tap-the-exposure-value.jpg](101-FAIL-type-a-value-tap-the-exposure-value.jpg)

### 102-editor-ai-tab.jpg

![102-editor-ai-tab.jpg](102-editor-ai-tab.jpg)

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


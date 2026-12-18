# screens

# Screen tour on the emulator

- ok: Camera opens
Modes offered on this emulator: Beauty, Auto, Photo, Video, Pro, Pro video
- capture-beauty: saved 1280×960 in 21702 ms. Message: No face found: saved without retouch
- ok: Mode Beauty
- FAIL: Mode Auto: IllegalStateException: Timed out after 30s waiting for photo saved
- capture-photo: saved 1280×960 in 25196 ms. Message: none
- ok: Mode Photo
- Note: the shutter was not found by the name 'Stop recording' while recording; tapped it by position
- ok: Mode Video
- capture-pro: saved 1280×960 in 28156 ms. Message: none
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
- capture-for-editor: saved 1280×960 in 30278 ms. Message: none
- Editor from the camera thumbnail: opened with 960x1280
- ok: Editor opens from the camera thumbnail
- ok: Editor opens from Settings
- Editor: artemis2-crew 1920x2400, faces found by the editor: 4
- ok: Editor loads a portrait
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
- Eye size (Auto) slider to the right end: 100
- ok: Portrait tool Eye size
- FAIL: Portrait tool Slim: IllegalStateException: No Slim in the tool row
- FAIL: Portrait tool Face light: IllegalStateException: No Face light in the tool row
- Contour (Auto) slider to the right end: 100
- ok: Portrait tool Contour
- Manual Smooth: strokes after one drag over the cheek: 1
- Manual Smooth: eraser strokes: 1
- Manual Smooth: Undo inside the tool leaves 1 stroke(s)
- ok: Portrait Manual brush and eraser (Smooth)
- ok: Light tab
- Exposure (Auto) slider to the right end: 100
- ok: Light tool Exposure
- Brightness (Auto) slider to the right end: 100
- ok: Light tool Brightness
- Contrast (Auto) slider to the left end: -100
- ok: Light tool Contrast
- Highlights (Auto) slider to the right end: 100
- ok: Light tool Highlights
- Shadows (Auto) slider to the right end: 100
- ok: Light tool Shadows
- Whites (Auto) slider to the left end: -100
- ok: Light tool Whites
- FAIL: Light tool Blacks: IllegalStateException: No Blacks in the tool row
- ok: Colour tab
- Temperature (Auto) slider to the right end: 100
- ok: Colour tool Temperature
- Tint (Auto) slider to the right end: 100
- ok: Colour tool Tint
- Vibrance (Auto) slider to the left end: -100
- ok: Colour tool Vibrance
- Saturation (Auto) slider to the right end: 100
- ok: Colour tool Saturation
- ok: Detail tab
- Texture (Auto) slider to the right end: 100
- ok: Detail tool Texture
- Clarity (Auto) slider to the right end: 100
- ok: Detail tool Clarity
- Dehaze (Auto) slider to the left end: -100
- ok: Detail tool Dehaze
- Sharpen (Auto) slider to the right end: 100
- ok: Detail tool Sharpen
- Noise (Auto) slider to the right end: 100
- ok: Detail tool Noise
- Colour noise (Auto) slider to the left end: 0
- ok: Detail tool Colour noise
- Vignette (Auto) slider to the right end: 100
- ok: Detail tool Vignette
- Grain (Auto) slider to the right end: 100
- ok: Detail tool Grain
- FAIL: AI tab: download the denoise model and run it: IllegalStateException: No AI denoise tool
- FAIL: Split view: IllegalStateException: Not on screen: BySelector [DESC='\QHide split view\E']
- ok: Hold to see the original
- FAIL: Pinch zoom and full-size detail: IllegalStateException: Timed out after 30s waiting for detail patch
- Undo/redo: 10 step(s) -> 10 after undo and redo
- ok: Editor undo and redo
- Steps before save: Smooth 100 Auto, Whiten 100 Auto, Eye size 100 Auto, Smooth 55 Manual, Exposure 100 Auto, Shadows 100 Auto, Temperature 100 Auto, Vibrance -100 Auto, Clarity 100 Auto, Sharpen 100 Auto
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

### 005-FAIL-mode-auto.jpg

![005-FAIL-mode-auto.jpg](005-FAIL-mode-auto.jpg)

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

### 018-front-camera.jpg

![018-front-camera.jpg](018-front-camera.jpg)

### 019-FAIL-front-camera.jpg

![019-FAIL-front-camera.jpg](019-FAIL-front-camera.jpg)

### 020-FAIL-live-sensor-info.jpg

![020-FAIL-live-sensor-info.jpg](020-FAIL-live-sensor-info.jpg)

### 021-FAIL-preset-editor-sheet.jpg

![021-FAIL-preset-editor-sheet.jpg](021-FAIL-preset-editor-sheet.jpg)

### 022-settings-01.jpg

![022-settings-01.jpg](022-settings-01.jpg)

### 023-settings-02.jpg

![023-settings-02.jpg](023-settings-02.jpg)

### 024-settings-03.jpg

![024-settings-03.jpg](024-settings-03.jpg)

### 025-settings-04.jpg

![025-settings-04.jpg](025-settings-04.jpg)

### 026-settings-05.jpg

![026-settings-05.jpg](026-settings-05.jpg)

### 027-settings-06.jpg

![027-settings-06.jpg](027-settings-06.jpg)

### 028-settings-07.jpg

![028-settings-07.jpg](028-settings-07.jpg)

### 029-settings-08.jpg

![029-settings-08.jpg](029-settings-08.jpg)

### 030-settings-09.jpg

![030-settings-09.jpg](030-settings-09.jpg)

### 031-settings-10.jpg

![031-settings-10.jpg](031-settings-10.jpg)

### 032-settings-11.jpg

![032-settings-11.jpg](032-settings-11.jpg)

### 033-settings-12.jpg

![033-settings-12.jpg](033-settings-12.jpg)

### 034-settings-13.jpg

![034-settings-13.jpg](034-settings-13.jpg)

### 035-settings-14.jpg

![035-settings-14.jpg](035-settings-14.jpg)

### 036-settings-15.jpg

![036-settings-15.jpg](036-settings-15.jpg)

### 037-settings-16.jpg

![037-settings-16.jpg](037-settings-16.jpg)

### 038-settings-17.jpg

![038-settings-17.jpg](038-settings-17.jpg)

### 039-settings-18.jpg

![039-settings-18.jpg](039-settings-18.jpg)

### 040-settings-19.jpg

![040-settings-19.jpg](040-settings-19.jpg)

### 041-settings-20.jpg

![041-settings-20.jpg](041-settings-20.jpg)

### 042-lab-start.jpg

![042-lab-start.jpg](042-lab-start.jpg)

### 043-lab-01.jpg

![043-lab-01.jpg](043-lab-01.jpg)

### 044-lab-02.jpg

![044-lab-02.jpg](044-lab-02.jpg)

### 045-lab-03.jpg

![045-lab-03.jpg](045-lab-03.jpg)

### 046-lab-04.jpg

![046-lab-04.jpg](046-lab-04.jpg)

### 047-lab-05.jpg

![047-lab-05.jpg](047-lab-05.jpg)

### 048-lab-06.jpg

![048-lab-06.jpg](048-lab-06.jpg)

### 049-lab-07.jpg

![049-lab-07.jpg](049-lab-07.jpg)

### 050-lab-08.jpg

![050-lab-08.jpg](050-lab-08.jpg)

### 051-capture-for-editor-after.jpg

![051-capture-for-editor-after.jpg](051-capture-for-editor-after.jpg)

### 052-editor-from-thumbnail.jpg

![052-editor-from-thumbnail.jpg](052-editor-from-thumbnail.jpg)

### 053-editor-intro.jpg

![053-editor-intro.jpg](053-editor-intro.jpg)

### 054-editor-loaded.jpg

![054-editor-loaded.jpg](054-editor-loaded.jpg)

### 055-editor-smooth.jpg

![055-editor-smooth.jpg](055-editor-smooth.jpg)

### 056-editor-smooth-end.jpg

![056-editor-smooth-end.jpg](056-editor-smooth-end.jpg)

### 057-editor-acne.jpg

![057-editor-acne.jpg](057-editor-acne.jpg)

### 058-editor-acne-end.jpg

![058-editor-acne-end.jpg](058-editor-acne-end.jpg)

### 059-editor-skin-tone.jpg

![059-editor-skin-tone.jpg](059-editor-skin-tone.jpg)

### 060-editor-skin-tone-end.jpg

![060-editor-skin-tone-end.jpg](060-editor-skin-tone-end.jpg)

### 061-editor-redness.jpg

![061-editor-redness.jpg](061-editor-redness.jpg)

### 062-editor-redness-end.jpg

![062-editor-redness-end.jpg](062-editor-redness-end.jpg)

### 063-editor-dark-circles.jpg

![063-editor-dark-circles.jpg](063-editor-dark-circles.jpg)

### 064-editor-dark-circles-end.jpg

![064-editor-dark-circles-end.jpg](064-editor-dark-circles-end.jpg)

### 065-editor-whiten.jpg

![065-editor-whiten.jpg](065-editor-whiten.jpg)

### 066-editor-whiten-end.jpg

![066-editor-whiten-end.jpg](066-editor-whiten-end.jpg)

### 067-FAIL-portrait-tool-eyes.jpg

![067-FAIL-portrait-tool-eyes.jpg](067-FAIL-portrait-tool-eyes.jpg)

### 068-editor-eye-size.jpg

![068-editor-eye-size.jpg](068-editor-eye-size.jpg)

### 069-editor-eye-size-end.jpg

![069-editor-eye-size-end.jpg](069-editor-eye-size-end.jpg)

### 070-FAIL-portrait-tool-slim.jpg

![070-FAIL-portrait-tool-slim.jpg](070-FAIL-portrait-tool-slim.jpg)

### 071-FAIL-portrait-tool-face-light.jpg

![071-FAIL-portrait-tool-face-light.jpg](071-FAIL-portrait-tool-face-light.jpg)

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

### 078-editor-exposure.jpg

![078-editor-exposure.jpg](078-editor-exposure.jpg)

### 079-editor-exposure-end.jpg

![079-editor-exposure-end.jpg](079-editor-exposure-end.jpg)

### 080-editor-brightness.jpg

![080-editor-brightness.jpg](080-editor-brightness.jpg)

### 081-editor-brightness-end.jpg

![081-editor-brightness-end.jpg](081-editor-brightness-end.jpg)

### 082-editor-contrast.jpg

![082-editor-contrast.jpg](082-editor-contrast.jpg)

### 083-editor-contrast-end.jpg

![083-editor-contrast-end.jpg](083-editor-contrast-end.jpg)

### 084-editor-highlights.jpg

![084-editor-highlights.jpg](084-editor-highlights.jpg)

### 085-editor-highlights-end.jpg

![085-editor-highlights-end.jpg](085-editor-highlights-end.jpg)

### 086-editor-shadows.jpg

![086-editor-shadows.jpg](086-editor-shadows.jpg)

### 087-editor-shadows-end.jpg

![087-editor-shadows-end.jpg](087-editor-shadows-end.jpg)

### 088-editor-whites.jpg

![088-editor-whites.jpg](088-editor-whites.jpg)

### 089-editor-whites-end.jpg

![089-editor-whites-end.jpg](089-editor-whites-end.jpg)

### 090-FAIL-light-tool-blacks.jpg

![090-FAIL-light-tool-blacks.jpg](090-FAIL-light-tool-blacks.jpg)

### 091-editor-color-tab.jpg

![091-editor-color-tab.jpg](091-editor-color-tab.jpg)

### 092-editor-temperature.jpg

![092-editor-temperature.jpg](092-editor-temperature.jpg)

### 093-editor-temperature-end.jpg

![093-editor-temperature-end.jpg](093-editor-temperature-end.jpg)

### 094-editor-tint.jpg

![094-editor-tint.jpg](094-editor-tint.jpg)

### 095-editor-tint-end.jpg

![095-editor-tint-end.jpg](095-editor-tint-end.jpg)

### 096-editor-vibrance.jpg

![096-editor-vibrance.jpg](096-editor-vibrance.jpg)

### 097-editor-vibrance-end.jpg

![097-editor-vibrance-end.jpg](097-editor-vibrance-end.jpg)

### 098-editor-saturation.jpg

![098-editor-saturation.jpg](098-editor-saturation.jpg)

### 099-editor-saturation-end.jpg

![099-editor-saturation-end.jpg](099-editor-saturation-end.jpg)

### 100-editor-detail-tab.jpg

![100-editor-detail-tab.jpg](100-editor-detail-tab.jpg)

### 101-editor-texture.jpg

![101-editor-texture.jpg](101-editor-texture.jpg)

### 102-editor-texture-end.jpg

![102-editor-texture-end.jpg](102-editor-texture-end.jpg)

### 103-editor-clarity.jpg

![103-editor-clarity.jpg](103-editor-clarity.jpg)

### 104-editor-clarity-end.jpg

![104-editor-clarity-end.jpg](104-editor-clarity-end.jpg)

### 105-editor-dehaze.jpg

![105-editor-dehaze.jpg](105-editor-dehaze.jpg)

### 106-editor-dehaze-end.jpg

![106-editor-dehaze-end.jpg](106-editor-dehaze-end.jpg)

### 107-editor-sharpen.jpg

![107-editor-sharpen.jpg](107-editor-sharpen.jpg)

### 108-editor-sharpen-end.jpg

![108-editor-sharpen-end.jpg](108-editor-sharpen-end.jpg)

### 109-editor-noise.jpg

![109-editor-noise.jpg](109-editor-noise.jpg)

### 110-editor-noise-end.jpg

![110-editor-noise-end.jpg](110-editor-noise-end.jpg)

### 111-editor-colour-noise.jpg

![111-editor-colour-noise.jpg](111-editor-colour-noise.jpg)

### 112-editor-colour-noise-end.jpg

![112-editor-colour-noise-end.jpg](112-editor-colour-noise-end.jpg)

### 113-editor-vignette.jpg

![113-editor-vignette.jpg](113-editor-vignette.jpg)

### 114-editor-vignette-end.jpg

![114-editor-vignette-end.jpg](114-editor-vignette-end.jpg)

### 115-editor-grain.jpg

![115-editor-grain.jpg](115-editor-grain.jpg)

### 116-editor-grain-end.jpg

![116-editor-grain-end.jpg](116-editor-grain-end.jpg)

### 117-editor-ai-tab.jpg

![117-editor-ai-tab.jpg](117-editor-ai-tab.jpg)

### 118-FAIL-ai-tab-download-the-denoise-model-and-run-it.jpg

![118-FAIL-ai-tab-download-the-denoise-model-and-run-it.jpg](118-FAIL-ai-tab-download-the-denoise-model-and-run-it.jpg)

### 119-editor-split.jpg

![119-editor-split.jpg](119-editor-split.jpg)

### 120-editor-split-dragged.jpg

![120-editor-split-dragged.jpg](120-editor-split-dragged.jpg)

### 121-FAIL-split-view.jpg

![121-FAIL-split-view.jpg](121-FAIL-split-view.jpg)

### 122-editor-hold-before.jpg

![122-editor-hold-before.jpg](122-editor-hold-before.jpg)

### 123-FAIL-pinch-zoom-and-full-size-detail.jpg

![123-FAIL-pinch-zoom-and-full-size-detail.jpg](123-FAIL-pinch-zoom-and-full-size-detail.jpg)

### 124-editor-undo.jpg

![124-editor-undo.jpg](124-editor-undo.jpg)

### 125-editor-saved.jpg

![125-editor-saved.jpg](125-editor-saved.jpg)

### 126-editor-from-send.jpg

![126-editor-from-send.jpg](126-editor-from-send.jpg)

### 127-editor-from-edit.jpg

![127-editor-from-edit.jpg](127-editor-from-edit.jpg)


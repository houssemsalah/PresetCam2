# screens

# Screen tour on the emulator

- ok: Camera opens
Modes offered on this emulator: Beauty, Auto, Photo, Video, Pro, Pro video
- capture-beauty: saved 1280×960 in 10918 ms. Message: No face found: saved without retouch
- ok: Mode Beauty
- capture-auto: saved 1280×960 in 24523 ms. Message: none
- ok: Mode Auto
- capture-photo: saved 1280×960 in 17826 ms. Message: none
- ok: Mode Photo
- Note: the shutter was not found by the name 'Stop recording' while recording; tapped it by position
- ok: Mode Video
- capture-pro: saved 1280×960 in 13118 ms. Message: none
- ok: Mode Pro
- ok: Mode Pro video
- Teal & orange: chip not reachable by swiping, set directly
- FAIL: Looks panel: StaleObjectException: null
- FAIL: Front camera: IllegalStateException: Not on screen: BySelector [DESC='\QSwitch to back camera\E']
- FAIL: Live sensor info: IllegalStateException: Not on screen: BySelector [DESC='\QShow live sensor info\E']
- FAIL: Preset editor sheet: IllegalStateException: Not on screen: BySelector [DESC='\QEdit preset\E']
- Note: PresetCam was not in front (com.google.android.googlequicksearchbox); relaunched it
- ok: Settings pages
- FAIL: Camera Lab: IllegalStateException: 'Camera Lab' not found after scrolling
- capture-for-editor: saved 1280×960 in 15369 ms. Message: none
- FAIL: Editor opens from the camera thumbnail: IllegalStateException: Not on screen: BySelector [DESC='Edit last photo.*']
- ok: Editor opens from Settings
- Editor: artemis2-crew 1920x2400, faces found by the editor: 4
- ok: Editor loads a portrait
- Smooth (Auto) slider to the right end: 100
- ok: Portrait tool Smooth
- FAIL: Portrait tool Acne: IllegalStateException: No slider for Acne
- FAIL: Portrait tool Skin tone: IllegalStateException: No Skin tone in the tool row
- FAIL: Portrait tool Redness: IllegalStateException: No Redness in the tool row
- FAIL: Portrait tool Dark circles: IllegalStateException: No Dark circles in the tool row
- FAIL: Portrait tool Whiten: IllegalStateException: No Whiten in the tool row
- FAIL: Portrait tool Eyes: IllegalStateException: No Eyes in the tool row
- FAIL: Portrait tool Eye size: IllegalStateException: No Eye size in the tool row
- FAIL: Portrait tool Slim: IllegalStateException: No Slim in the tool row
- FAIL: Portrait tool Face light: IllegalStateException: No Face light in the tool row
- FAIL: Portrait tool Contour: IllegalStateException: No Contour in the tool row
- FAIL: Portrait Manual brush and eraser (Smooth): IllegalStateException: No Smooth tool
- FAIL: Light tab: IllegalStateException: Not on screen: BySelector [TEXT='\QLight\E']
- FAIL: Light tool Exposure: IllegalStateException: No Exposure in the tool row
- FAIL: Light tool Brightness: IllegalStateException: No Brightness in the tool row
- FAIL: Light tool Contrast: IllegalStateException: No Contrast in the tool row
- FAIL: Light tool Highlights: IllegalStateException: No Highlights in the tool row
- FAIL: Light tool Shadows: IllegalStateException: No Shadows in the tool row
- FAIL: Light tool Whites: IllegalStateException: No Whites in the tool row
- FAIL: Light tool Blacks: IllegalStateException: No Blacks in the tool row
- FAIL: Colour tab: IllegalStateException: Not on screen: BySelector [TEXT='\QColour\E']
- FAIL: Colour tool Temperature: IllegalStateException: No Temperature in the tool row
- FAIL: Colour tool Tint: IllegalStateException: No Tint in the tool row
- FAIL: Colour tool Vibrance: IllegalStateException: No Vibrance in the tool row
- FAIL: Colour tool Saturation: IllegalStateException: No Saturation in the tool row
- FAIL: Detail tab: IllegalStateException: Not on screen: BySelector [TEXT='\QDetail\E']
- FAIL: Detail tool Texture: IllegalStateException: No Texture in the tool row
- FAIL: Detail tool Clarity: IllegalStateException: No Clarity in the tool row
- FAIL: Detail tool Dehaze: IllegalStateException: No Dehaze in the tool row
- FAIL: Detail tool Sharpen: IllegalStateException: No Sharpen in the tool row
- FAIL: Detail tool Noise: IllegalStateException: No Noise in the tool row
- FAIL: Detail tool Colour noise: IllegalStateException: No Colour noise in the tool row
- FAIL: Detail tool Vignette: IllegalStateException: No Vignette in the tool row
- FAIL: Detail tool Grain: IllegalStateException: No Grain in the tool row
- FAIL: AI tab: download the denoise model and run it: IllegalStateException: Not on screen: BySelector [TEXT='\QAI\E']
- Split view button after the drag says: Hide split view
- ok: Split view
- ok: Hold to see the original
- Detail patch while zoomed in: false
- Detail patch after zooming out: false
- ok: Pinch zoom and full-size detail
- Undo/redo: 1 step(s) -> 1 after undo and redo
- ok: Editor undo and redo
- Steps before save: Smooth 100 Auto
- Save says: Saved a copy in Pictures/PresetCam. Your original is unchanged.
- ok: Editor save
- PresetCam offered for SEND of a photo: true
- Gallery Share to PresetCam: editor opened 512x512
- ok: Gallery Share to PresetCam
- PresetCam offered for EDIT of a photo: false
- Gallery Edit with PresetCam: editor opened 512x512
- ok: Gallery Edit with PresetCam

40 step(s) failed.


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

### 041-FAIL-camera-lab.jpg

![041-FAIL-camera-lab.jpg](041-FAIL-camera-lab.jpg)

### 042-capture-for-editor-after.jpg

![042-capture-for-editor-after.jpg](042-capture-for-editor-after.jpg)

### 043-FAIL-editor-opens-from-the-camera-thumbnail.jpg

![043-FAIL-editor-opens-from-the-camera-thumbnail.jpg](043-FAIL-editor-opens-from-the-camera-thumbnail.jpg)

### 044-editor-intro.jpg

![044-editor-intro.jpg](044-editor-intro.jpg)

### 045-editor-loaded.jpg

![045-editor-loaded.jpg](045-editor-loaded.jpg)

### 046-editor-smooth.jpg

![046-editor-smooth.jpg](046-editor-smooth.jpg)

### 047-editor-smooth-end.jpg

![047-editor-smooth-end.jpg](047-editor-smooth-end.jpg)

### 048-editor-acne.jpg

![048-editor-acne.jpg](048-editor-acne.jpg)

### 049-FAIL-portrait-tool-acne.jpg

![049-FAIL-portrait-tool-acne.jpg](049-FAIL-portrait-tool-acne.jpg)

### 050-FAIL-portrait-tool-skin-tone.jpg

![050-FAIL-portrait-tool-skin-tone.jpg](050-FAIL-portrait-tool-skin-tone.jpg)

### 051-FAIL-portrait-tool-redness.jpg

![051-FAIL-portrait-tool-redness.jpg](051-FAIL-portrait-tool-redness.jpg)

### 052-FAIL-portrait-tool-dark-circles.jpg

![052-FAIL-portrait-tool-dark-circles.jpg](052-FAIL-portrait-tool-dark-circles.jpg)

### 053-FAIL-portrait-tool-whiten.jpg

![053-FAIL-portrait-tool-whiten.jpg](053-FAIL-portrait-tool-whiten.jpg)

### 054-FAIL-portrait-tool-eyes.jpg

![054-FAIL-portrait-tool-eyes.jpg](054-FAIL-portrait-tool-eyes.jpg)

### 055-FAIL-portrait-tool-eye-size.jpg

![055-FAIL-portrait-tool-eye-size.jpg](055-FAIL-portrait-tool-eye-size.jpg)

### 056-FAIL-portrait-tool-slim.jpg

![056-FAIL-portrait-tool-slim.jpg](056-FAIL-portrait-tool-slim.jpg)

### 057-FAIL-portrait-tool-face-light.jpg

![057-FAIL-portrait-tool-face-light.jpg](057-FAIL-portrait-tool-face-light.jpg)

### 058-FAIL-portrait-tool-contour.jpg

![058-FAIL-portrait-tool-contour.jpg](058-FAIL-portrait-tool-contour.jpg)

### 059-FAIL-portrait-manual-brush-and-eraser-smooth-.jpg

![059-FAIL-portrait-manual-brush-and-eraser-smooth-.jpg](059-FAIL-portrait-manual-brush-and-eraser-smooth-.jpg)

### 060-FAIL-light-tab.jpg

![060-FAIL-light-tab.jpg](060-FAIL-light-tab.jpg)

### 061-FAIL-light-tool-exposure.jpg

![061-FAIL-light-tool-exposure.jpg](061-FAIL-light-tool-exposure.jpg)

### 062-FAIL-light-tool-brightness.jpg

![062-FAIL-light-tool-brightness.jpg](062-FAIL-light-tool-brightness.jpg)

### 063-FAIL-light-tool-contrast.jpg

![063-FAIL-light-tool-contrast.jpg](063-FAIL-light-tool-contrast.jpg)

### 064-FAIL-light-tool-highlights.jpg

![064-FAIL-light-tool-highlights.jpg](064-FAIL-light-tool-highlights.jpg)

### 065-FAIL-light-tool-shadows.jpg

![065-FAIL-light-tool-shadows.jpg](065-FAIL-light-tool-shadows.jpg)

### 066-FAIL-light-tool-whites.jpg

![066-FAIL-light-tool-whites.jpg](066-FAIL-light-tool-whites.jpg)

### 067-FAIL-light-tool-blacks.jpg

![067-FAIL-light-tool-blacks.jpg](067-FAIL-light-tool-blacks.jpg)

### 068-FAIL-colour-tab.jpg

![068-FAIL-colour-tab.jpg](068-FAIL-colour-tab.jpg)

### 069-FAIL-colour-tool-temperature.jpg

![069-FAIL-colour-tool-temperature.jpg](069-FAIL-colour-tool-temperature.jpg)

### 070-FAIL-colour-tool-tint.jpg

![070-FAIL-colour-tool-tint.jpg](070-FAIL-colour-tool-tint.jpg)

### 071-FAIL-colour-tool-vibrance.jpg

![071-FAIL-colour-tool-vibrance.jpg](071-FAIL-colour-tool-vibrance.jpg)

### 072-FAIL-colour-tool-saturation.jpg

![072-FAIL-colour-tool-saturation.jpg](072-FAIL-colour-tool-saturation.jpg)

### 073-FAIL-detail-tab.jpg

![073-FAIL-detail-tab.jpg](073-FAIL-detail-tab.jpg)

### 074-FAIL-detail-tool-texture.jpg

![074-FAIL-detail-tool-texture.jpg](074-FAIL-detail-tool-texture.jpg)

### 075-FAIL-detail-tool-clarity.jpg

![075-FAIL-detail-tool-clarity.jpg](075-FAIL-detail-tool-clarity.jpg)

### 076-FAIL-detail-tool-dehaze.jpg

![076-FAIL-detail-tool-dehaze.jpg](076-FAIL-detail-tool-dehaze.jpg)

### 077-FAIL-detail-tool-sharpen.jpg

![077-FAIL-detail-tool-sharpen.jpg](077-FAIL-detail-tool-sharpen.jpg)

### 078-FAIL-detail-tool-noise.jpg

![078-FAIL-detail-tool-noise.jpg](078-FAIL-detail-tool-noise.jpg)

### 079-FAIL-detail-tool-colour-noise.jpg

![079-FAIL-detail-tool-colour-noise.jpg](079-FAIL-detail-tool-colour-noise.jpg)

### 080-FAIL-detail-tool-vignette.jpg

![080-FAIL-detail-tool-vignette.jpg](080-FAIL-detail-tool-vignette.jpg)

### 081-FAIL-detail-tool-grain.jpg

![081-FAIL-detail-tool-grain.jpg](081-FAIL-detail-tool-grain.jpg)

### 082-FAIL-ai-tab-download-the-denoise-model-and-run-it.jpg

![082-FAIL-ai-tab-download-the-denoise-model-and-run-it.jpg](082-FAIL-ai-tab-download-the-denoise-model-and-run-it.jpg)

### 083-editor-split.jpg

![083-editor-split.jpg](083-editor-split.jpg)

### 084-editor-split-dragged.jpg

![084-editor-split-dragged.jpg](084-editor-split-dragged.jpg)

### 085-editor-hold-before.jpg

![085-editor-hold-before.jpg](085-editor-hold-before.jpg)

### 086-editor-zoomed-detail.jpg

![086-editor-zoomed-detail.jpg](086-editor-zoomed-detail.jpg)

### 087-editor-undo.jpg

![087-editor-undo.jpg](087-editor-undo.jpg)

### 088-editor-saved.jpg

![088-editor-saved.jpg](088-editor-saved.jpg)

### 089-editor-from-send.jpg

![089-editor-from-send.jpg](089-editor-from-send.jpg)

### 090-editor-from-edit.jpg

![090-editor-from-edit.jpg](090-editor-from-edit.jpg)


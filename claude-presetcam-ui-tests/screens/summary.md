# Screen tour on the emulator

- ok: Camera opens
Modes offered on this emulator: Beauty, Auto, Photo, Video, Pro, Pro video
- capture-beauty: saved 1280×960 in 13355 ms. Message: No face found: saved without retouch
- ok: Mode Beauty
- capture-auto: saved 1280×960 in 25682 ms. Message: none
- ok: Mode Auto
- capture-photo: saved 1280×960 in 11684 ms. Message: none
- ok: Mode Photo
- FAIL: Mode Video: IllegalStateException: Not on screen: BySelector [DESC='\QStop recording\E']
- FAIL: Mode Pro: IllegalStateException: Timed out after 5s waiting for mode Pro
- FAIL: Mode Pro video: IllegalStateException: Timed out after 5s waiting for mode Pro video
- FAIL: Looks panel: IllegalStateException: Timed out after 5s waiting for mode Photo
- FAIL: Front camera: IllegalStateException: Not on screen: BySelector [DESC='\QSwitch to back camera\E']
- ok: Live sensor info
- ok: Preset editor sheet
- FAIL: Settings pages: IllegalStateException: Not on screen: BySelector [DESC='\QSettings\E']
- FAIL: Camera Lab: IllegalStateException: Not on screen: BySelector [DESC='\QSettings\E']
- FAIL: Editor opens: IllegalStateException: Not on screen: BySelector [DESC='\QSettings\E']
- FAIL: Editor loads a portrait: NullPointerException: Cannot run onActivity since Activity has been destroyed already
- FAIL: Editor tool Smooth skin: IllegalStateException: 'Smooth skin' not found after scrolling
- FAIL: Editor tool Eyes: IllegalStateException: 'Eyes' not found after scrolling
- FAIL: Editor tool Teeth: IllegalStateException: 'Teeth' not found after scrolling
- FAIL: Editor tool Face light: IllegalStateException: 'Face light' not found after scrolling
- FAIL: Editor AI tool without a model: IllegalStateException: 'AI denoise' not found after scrolling
- FAIL: Editor before/after and detail: IllegalStateException: No edited preview on screen
- FAIL: Editor undo and redo: IllegalStateException: Not on screen: BySelector [DESC='\QUndo\E']
- FAIL: Editor save copy: IllegalStateException: Not on screen: BySelector [TEXT='\QSave copy\E']

17 step(s) failed.

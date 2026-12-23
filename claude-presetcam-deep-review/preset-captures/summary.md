
## C17 favourite long-press

| Case | Preset | Camera | Strip | Files saved | Dimensions | Preset tag | Verdict | Note |
|---|---|---|---|---|---|---|---|---|
| C17 | Daylight RAW | back | browser star | - | - | - | PASS | Daylight RAW → favourite |
| C17 | Daylight RAW | back | long-press | - | - | - | PASS | Daylight RAW → not favourite |
| C17 | Daily | back | - | - | - | - | FAIL | Daily → not favourite: still on the strip after unstarring |
| C17 | Daily | back | - | - | - | - | FAIL | Daily → favourite: null |

2 failure(s) in "C17 favourite long-press".
- C17 Daily → not favourite: still on the strip after unstarring
- C17 Daily → favourite: null

## Front camera presets

| Case | Preset | Camera | Strip | Files saved | Dimensions | Preset tag | Verdict | Note |
|---|---|---|---|---|---|---|---|---|
| P18 | Selfie natural | front | already selected | - | - | - | FAIL | IllegalStateException: Timed out after 120s waiting for photo saved |
| P21 | Selfie portrait | front | strip | - | - | - | FAIL | IllegalStateException: Timed out after 120s waiting for photo saved |
| P23 | Selfie night | front | strip | - | - | - | FAIL | IllegalStateException: Timed out after 120s waiting for photo saved |
| P25 | Vlog selfie | front | strip | - | - | - | FAIL | IllegalStateException: Timed out after 15s waiting for recording to start; message: On this phone “Vlog selfie” changes: 1080p isn't available here, so it records 720p; Standard stabilisation isn't available on this camera,  |

4 failure(s) in "Front camera presets".
- P18 Selfie natural: IllegalStateException: Timed out after 120s waiting for photo saved
- P21 Selfie portrait: IllegalStateException: Timed out after 120s waiting for photo saved
- P23 Selfie night: IllegalStateException: Timed out after 120s waiting for photo saved
- P25 Vlog selfie: IllegalStateException: Timed out after 15s waiting for recording to start

## Back camera photo presets

| Case | Preset | Camera | Strip | Files saved | Dimensions | Preset tag | Verdict | Note |
|---|---|---|---|---|---|---|---|---|
| P01 | Daily | back | strip | jpeg in 3.64s | 1280×960 | PresetCam preset: Daily | PASS | - |
| P02 | Daylight RAW | back | strip | jpeg in 3.012s | 1280×960 | PresetCam preset: Daylight RAW | PASS | message: On this phone “Daylight RAW” changes: This camera has no Daylight white balance, so it is automatic; RAW fallback after capture: This camera could not save the RAW (DNG) file, so the photo is JPEG only |
| P04 | Night | back | strip | jpeg in 2.694s | 1280×960 | PresetCam preset: Night | PASS | - |
| P06 | Action | back | strip | jpeg in 1.681s | 1280×960 | PresetCam preset: Action | PASS | message: On this phone “Action” changes: This camera doesn't allow manual ISO and shutter, so exposure is automatic |
| P10 | Landscape | back | strip | jpeg in 7.713s | 1280×960 | PresetCam preset: Landscape | PASS | RAW fallback: this camera has no RAW, planner saves JPEG; message: On this phone “Landscape” changes: This camera doesn't give RAW to apps, so a JPEG is saved |
| P11 | Architecture 0.6x | back | strip | jpeg in 7.026s | 1280×960 | PresetCam preset: Architecture 0.6x | PASS | RAW fallback: this camera has no RAW, planner saves JPEG; message: On this phone “Architecture 0.6x” changes: This camera doesn't give RAW to apps, so a JPEG is saved; 0.6x is outside this camera's range, so |
| P12 | Portrait 3x warm | back | strip | jpeg in 7.748s | 1280×960 | PresetCam preset: Portrait 3x warm | PASS | message: On this phone “Portrait 3x warm” changes: 3x is outside this camera's range, so 1x is used |
| P14 | Close-up / macro | back | strip | jpeg in 3.371s | 1280×960 | PresetCam preset: Close-up / macro | PASS | - |
| P15 | Concert | back | strip | jpeg in 2.925s | 1280×960 | PresetCam preset: Concert | PASS | RAW fallback: this camera has no RAW, planner saves JPEG; message: On this phone “Concert” changes: This camera doesn't give RAW to apps, so a JPEG is saved; 2x is outside this camera's range, so 1x is used  |
| P16 | Kids & pets | back | strip | jpeg in 1.675s | 1280×960 | PresetCam preset: Kids & pets | PASS | message: On this phone “Kids & pets” changes: This camera doesn't allow manual ISO and shutter, so exposure is automatic |
| P44 | Moon | back | strip | jpeg in 5.069s | 1280×960 | PresetCam preset: Moon | PASS | message: On this phone “Moon” changes: 10x is outside this camera's range, so 1x is used; This camera doesn't allow manual ISO and shutter, so exposu |
| P46 | Street zone focus | back | strip | jpeg in 4.247s | 1280×960 | PresetCam preset: Street zone focus | PASS | message: On this phone “Street zone focus” changes: This camera doesn't allow manual ISO and shutter, so exposure is automatic |
| P47 | Backlit portrait | back | strip | jpeg in 2.812s | 1280×960 | PresetCam preset: Backlit portrait | PASS | message: On this phone “Backlit portrait” changes: 3x is outside this camera's range, so 1x is used |
| P48 | Snow & beach | back | strip | jpeg in 3.041s | 1280×960 | PresetCam preset: Snow & beach | PASS | - |
| P51 | HDR merge | back | strip | jpeg in 9.106s | 1280×960 | PresetCam preset: HDR merge | PASS | - |

0 failure(s) in "Back camera photo presets".

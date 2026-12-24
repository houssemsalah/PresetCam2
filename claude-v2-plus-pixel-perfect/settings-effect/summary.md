# Settings: persisted and their effect, on the emulator

Starting settings: {"sharpening":"LIGHT","noiseReduction":"ADAPTIVE","autoLensSwitching":false,"capturePriority":"QUALITY","autoHdr":true,"ultraHdrPriority":"ULTRA_HDR","gradeVendorPhotos":false,"looksKeepUltraHdr":false,"videoStabilization":"STANDARD","hdrVideo":false,"grid":"OFF","flash":"AUTO","protectSkinTones":true,"antiBanding":"AUTO","haptics":true,"photoAspect":"RATIO_4_3","photoMegapixels":0,"hiRes":false,"volumeKeys":"SHUTTER","burstOnHold":true,"quickShutter":true,"focusFirst":false,"autoIsoMax":0,"autoSlowestShutter":0,"shutterSound":false,"recordingSounds":false,"followSilentMode":true,"mirrorSelfies":true,"keepRetouchOriginal":true,"locationTags":false,"focusEnhancer":true,"showLevel":false,"showHistogram":false,"floatingShutter":false,"motionPhoto":false,"palmShutter":false,"voiceShutter":false}

Settings file after the changes: {"sharpening":"OFF","noiseReduction":"MINIMAL","autoLensSwitching":false,"capturePriority":"SPEED","autoHdr":true,"ultraHdrPriority":"ULTRA_HDR","gradeVendorPhotos":true,"looksKeepUltraHdr":false,"videoStabilization":"STANDARD","hdrVideo":false,"grid":"THIRDS","flash":"AUTO","protectSkinTones":false,"antiBanding":"HZ_50","haptics":true,"photoAspect":"RATIO_4_3","photoMegapixels":0,"hiRes":false,"volumeKeys":"SHUTTER","burstOnHold":true,"quickShutter":false,"focusFirst":false,"autoIsoMax":0,"autoSlowestShutter":0,"shutterSound":false,"recordingSounds":false,"followSilentMode":true,"mirrorSelfies":true,"keepRetouchOriginal":false,"locationTags":false,"focusEnhancer":true,"showLevel":false,"showHistogram":false,"floatingShutter":false,"motionPhoto":false,"palmShutter":false,"voiceShutter":false}

Camera lists edge modes [0], noise reduction modes [0]
| Case | Setting | Changed to | Persisted | Effect checked | Verdict |
|---|---|---|---|---|---|
| ST01 | sharpening | Off | file yes; screen after relaunch: shows Off | Camera2 session: OFF→EDGE_MODE 0; FULL→EDGE_MODE null (mode 2 not listed); LIGHT→EDGE_MODE null (mode 1 not listed) | PASS |
| ST02 | noiseReduction | Minimal | file yes; screen after relaunch: shows Minimal | Camera2 session: MINIMAL→NR_MODE null (mode 3 not listed); HIGH_QUALITY→NR_MODE null (mode 2 not listed); FAST→NR_MODE null (mode 1 not listed) | persisted only |
| ST03 | autoLensSwitching | row disabled | - | Row is disabled here (the emulator camera lists no physical lenses); a tap changed the setting: no. Auto lens switching / Needs a camera with separate lenses — not on this phone | N/A on emulator |
| ST04 | capturePriority | Fastest shot | file yes; screen after relaunch: shows Fastest shot | Bound ImageCapture: SPEED→captureMode ZERO_SHUTTER_LAG; QUALITY→captureMode MAXIMIZE_QUALITY | PASS |
| ST06 | ultraHdrPriority | row disabled | - | Row is disabled here (the emulator camera cannot save Ultra HDR); a tap changed the setting: no. Ultra HDR priority / This phone's camera can't save Ultra HDR photos | N/A on emulator |
| ST07 | gradeVendorPhotos | switch false → true | file yes; screen after relaunch: switch true | Vendor Night/Portrait processing; modes offered here: Beauty, Auto, Photo, Video, Pro, Pro video, Panorama, RAW HDR | persisted only |
| ST08 | looksKeepUltraHdr | row disabled | - | Row is disabled here (the emulator camera cannot save Ultra HDR); a tap changed the setting: no. Keep Ultra HDR with looks / This phone's camera can't save Ultra HDR photos | N/A on emulator |
| ST11 | grid | 3 × 3 | file yes; screen after relaunch: shows 3 × 3 | THIRDS: vertical lines at x=[359, 719], horizontal at y=[681, 1161] (screen 1080x2400, a third of the width = 360 px); SQUARE: vertical lines at x=[359, 719], horizontal at y=[381, 741, 1101, 1461] (screen 1080x2400, a third of the width = 360 px) | PASS |
| ST12 | flash | OFF, ON, AUTO (settings store) | No Settings row for the global flash: it can only be set per preset from the camera screen | camera has no flash unit: icon hidden by design, ImageCapture mode checked; OFF→flashMode 2, icon 'null'; ON→flashMode 1, icon 'null'; AUTO→flashMode 0, icon 'null' | PASS (effect); no Settings row |
| ST13 | protectSkinTones | switch true → false | file yes; screen after relaunch: switch false | Viewfinder GPU grade with a warm filter (warmth 0.6): skin protection weight on=0.8, off=0.0. Looks keep skin protection in their LUT whatever this setting says | PASS |
| ST14 | antiBanding | 50 Hz | file yes; screen after relaunch: shows 'Anti-flicker' | Camera lists [0, 3]. Session: HZ_50→null (not listed); HZ_60→null (not listed); OFF→0; AUTO→3 | FAIL |
| ST20 | quickShutter | switch true → false | file yes; screen after relaunch: switch false | quick shutter false: photo started while the finger was down = false, saved = true; quick shutter true: photo started while the finger was down = true, saved = true; hold the shutter set to Nothing for the check (was RECORD_VIDEO), restored | PASS |
| ST26 | keepRetouchOriginal | switch true → false | file yes; screen after relaunch: switch false | Beauty photo with Natural retouch: new '_original' copies with the setting off = 0, on = 1 | PASS |
| ST28 | focusEnhancer | row disabled | - | Row is disabled here (the emulator camera lists no physical lenses); a tap changed the setting: no. Focus enhancer / Needs a camera with separate lenses — not on this phone | N/A on emulator |

Original settings restored: yes

1 problem(s):
- ST14: Anti-flicker: Settings screen after relaunch shows 'Anti-flicker', expected 50 Hz

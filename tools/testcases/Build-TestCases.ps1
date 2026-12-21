# Builds docs/test-cases.csv: every device test case with description, steps, expected result and a
# result record (status, actual result, remarks, evidence). Run once; it refuses to overwrite results
# unless -Force. Record results afterwards with Set-Result.ps1.
param([switch]$Force)
$ErrorActionPreference = 'Stop'
$csv = Join-Path $PSScriptRoot '..\..\docs\test-cases.csv'
if ((Test-Path $csv) -and -not $Force) { throw "docs/test-cases.csv exists (it holds results). Use -Force to rebuild and lose them." }

$rows = New-Object System.Collections.Generic.List[object]
function T([string]$Id, [string]$Area, [string]$Pri, [string]$Title, [string]$Desc, [string]$Pre, [string]$Steps, [string]$Exp, [string]$Who, [string]$Ref) {
    $n = 0
    $numbered = ($Steps -split '\|' | ForEach-Object { $n++; "$n. $($_.Trim())" }) -join "`n"
    $rows.Add([pscustomobject][ordered]@{
        'ID' = $Id; 'Area' = $Area; 'Priority' = $Pri; 'Title' = $Title; 'Description' = $Desc
        'Preconditions' = $Pre; 'Steps' = $numbered; 'Expected result' = $Exp; 'Who' = $Who; 'Spec ref' = $Ref
        'Status' = 'Not run'; 'Actual result' = ''; 'Remarks' = ''; 'Evidence' = ''; 'Tested on' = ''; 'Build' = ''
    })
}

# ---------------------------------------------------------------- Setup
$a = 'Setup'
T 'S01' $a 'P0' 'Install over the old build' 'The CI debug APK must install over the existing app without losing data.' 'Phone connected with USB debugging; APK saved to Downloads.' 'adb install -r the APK|Open the app|Check presets, favourites and settings' 'Install reports Success; presets, favourites, settings and saved edits are still there.' 'Auto' 'B-22'
T 'S02' $a 'P1' 'Installed APK hash equals the extract' 'Every extract names the exact build it came from.' 'S01 done.' 'Run Extract everything and read apkSha256|adb shell sha256sum on the installed base.apk|Compare' 'The two SHA-256 values are identical; buildCommit matches the pushed commit.' 'Auto' 'B-02'
T 'S03' $a 'P1' 'First launch and permissions' 'The app asks for camera, microphone and location only when needed.' 'Fresh install or permissions revoked.' 'Launch|Grant camera|Start a video|Turn on location tags' 'No crash; each permission is asked once and the feature works after granting.' 'Both' 'S1'
T 'S04' $a 'P1' 'Free storage' 'RAW bursts and 25 MP photos need room.' 'None.' 'adb shell df /sdcard' 'At least 5 GB free.' 'Auto' 'S4'
T 'S05' $a 'P1' 'Clean log and known lab flags' 'Each batch starts from a known state so errors can be attributed.' 'App installed.' 'Settings > Clear diagnostics log|Set lab flags in shared_prefs/presetcam_lab.xml (force-stop first)|Relaunch' 'errors.log is empty; the three lab switches show the intended state.' 'Auto' 'S5'

# ---------------------------------------------------------------- This session's changes
$a = 'Changes of this session'
T 'N01' $a 'P0' 'Super-resolution timing' 'Smart photo with super-resolution must be fast enough to use (goal: under 60 s).' 'Lab switch Smart photo super-resolution on; phone steady.' 'Select Daily and the Smart chip|Take a photo|Wait for the save|Read events.log: Super-resolution line (align and splat times) and SMART timings|Pull the photo and read its size' 'Merge under 60 s in total; photo about 5774x4330; EXIF pixel size matches; no out-of-memory.' 'Auto' 'B-29'
T 'N02' $a 'P1' 'Super-resolution quality' 'The extra pixels must hold real detail, not smoothing.' 'N01 passes.' 'Shoot the same scene three ways: static, handheld, normal Smart (switch off)|Pull the photos|Compare 100 percent crops of text, foliage and fabric' 'Handheld super-resolution shows more real detail than normal Smart; static is no worse; no invented texture or halos.' 'Both' 'B-29'
T 'N03' $a 'P1' 'Super-resolution ghosting' 'Moving things must not double.' 'N01 passes.' 'Start the burst|Wave a hand through the frame|Inspect the result' 'No see-through or doubled hand; the moving area comes from one frame.' 'Both' 'B-29'
T 'N04' $a 'P1' 'Super-resolution stability' 'Repeated 25 MP merges must not exhaust memory (heap limit 512 MB).' 'N01 passes.' 'Take 5 super-resolution photos in a row|After each, read events.log|Check the process is still alive' 'All five saved; no out-of-memory entry; app never restarted.' 'Auto' 'B-29'
T 'N05' $a 'P0' 'RAW developer against the phone decoder' 'The in-app RAW developer must give a faithful picture.' 'A DNG from the Daylight RAW preset including a grey card or neutral surface, skin and sky.' 'Open the DNG in the editor with the lab switch off|Open it again with the switch on|Pull both renders|Compare neutral, skin, foliage, sky and a light source' 'Neutrals neutral; colours close to the phone decoder; blown highlights go white, not magenta; picture upright; opens in under 10 s.' 'Auto' 'B-08'
T 'N06' $a 'P1' 'RAW developer fallback' 'A file the developer cannot read must still open.' 'Lab switch on.' 'Rename a JPEG to .dng and open it|Open a non-Bayer DNG if available' 'The phone decoder is used; no crash; a log line says why.' 'Auto' 'B-08'
T 'N07' $a 'P0' 'Burst formats probe' 'Which camera-native formats can be captured in bursts at full size.' 'Phone steady, any lit scene.' 'Camera Lab > Test bursts|Read the report|Run it a second time' 'P010, YUV and RAW each deliver 8 of 8 full-size frames with a noise profile; second run within 20 percent of the first fps.' 'Auto' 'B-06'
T 'N08' $a 'P1' 'Highlight priority' 'Exposure steps down while a small bright subject clips on a dark frame.' 'Night city preset; histogram on; dark room with one bright lamp.' 'Aim at the lamp|Watch events.log for Highlight priority lines|Cover the lamp|Try Daily, Moon, Concert and Night (extension)' 'Steps of one third down to at most -2 EV; returns to 0 after covering; never active on the other four presets.' 'Both' 'B-14'
T 'N09' $a 'P1' 'Capture read-back and XMP' 'Each photo records what the plan promised against what the camera reported.' 'Daily preset.' 'Shoot a plain JPEG|Shoot an Ultra HDR photo (ultra-wide)|Read events.log Read-back line|Pull both and look for the pcc XMP block' 'Log line per photo; XMP block in the plain JPEG only; the Ultra HDR keeps its own XMP and gain map; both open.' 'Auto' 'B-11'
T 'N10' $a 'P2' 'Read-back reports a difference' 'A lens or exposure that differs from the plan is listed.' 'Manual-exposure preset such as Moon.' 'Shoot with the lens changed or exposure overridden|Read the Read-back line and the XMP Differences value' 'The difference is named (lens id, ISO or shutter).' 'Auto' 'B-11'
T 'N11' $a 'P1' 'Frame-rate fallback warning' 'When the camera records at a lower rate than planned, the app says so.' 'A 60 fps video preset on a combination that falls back.' 'Select the preset|Look at the warning chip|Check a time-lapse shows no such warning' 'Chip says it records 30 fps; no warning for time-lapse.' 'Both' 'B-12'
T 'N12' $a 'P2' 'Focus calibration display' 'Manual focus distances are marked approximate when the lens is uncalibrated.' 'Pro mode.' 'Open Pro > Focus|Read the distance label|Select Street zone focus' 'A tilde-equals sign precedes the distance if uncalibrated; the zone preset shows the approximate-distance note.' 'Auto' 'B-21'
T 'N13' $a 'P1' 'Noise profile in merged RAW' 'The merged DNG carries the camera noise model and is cleaner than a single frame.' 'Tripod or table, dim scene.' 'Shoot Tripod night RAW|Pull the DNG|Read tag 51041|Compare flat-patch noise with a single-frame DNG' 'Tag present; merged noise clearly lower; colours unchanged.' 'Both' 'B-10'
T 'N14' $a 'P1' 'Keep RAW bursts' 'With the switch on, every frame of a Night RAW burst is kept for later.' 'Lab switch Keep RAW bursts on; 5 GB free.' 'Shoot Tripod night RAW|List Pictures/PresetCam/Bursts|Turn the switch off and repeat' 'Frames minus one DNGs (about 25 MB each) in a time-stamped folder; none with the switch off.' 'Auto' 'B-36'
T 'N15' $a 'P1' 'Re-merge a kept burst' 'Kept frames can be merged again into a new DNG.' 'N14 passes.' 'Camera Lab > Re-merge > pick the frames|Pick a single file|Pick a non-DNG' 'New PC_REMERGE DNG opens; one file or a non-DNG gives a clear message and no file.' 'Both' 'B-36'
T 'N16' $a 'P0' 'Editor areas' 'Each Light, Colour and Detail tool can be limited to an area.' 'One photo open in the editor.' 'For Exposure, Highlights and Saturation pick each of: Whole, Top, Bottom, Centre, Edges, Shadows, Midtones, Highlights|Save a copy|Reopen the edit|Open the five older edit documents' 'Preview equals the saved copy; undo and redo work; the area is remembered; older edits load unchanged.' 'Auto' 'B-49'
T 'N17' $a 'P2' 'Defringe' 'Purple and green fringes on high-contrast edges are reduced.' 'Photo with purple fringes (dark branches against sky).' 'Apply Defringe at 100|Zoom to 100 percent|Check a flat purple object' 'Fringes fade; the flat purple object keeps its colour.' 'Both' 'B-45'
T 'N18' $a 'P2' 'Moire' 'Colour moire on fine patterns is reduced.' 'Photo of fabric or a screen.' 'Apply Moire|Compare before and after' 'Moire colour reduced; plain coloured areas unchanged.' 'Both' 'B-46'
T 'N19' $a 'P2' 'Halation' 'A warm glow appears around bright lights.' 'Night photo with lights.' 'Apply Halation at default and at zero|Try a dim photo' 'Warm glow around lights; none on a dim photo; zero gives an identical picture.' 'Auto' 'B-48'
T 'N20' $a 'P1' 'Edit provenance in XMP' 'A saved edit says whether it holds generated, reconstructed or reshaped content.' 'AI models downloaded.' 'Save one edit each with AI eraser, AI 2x, Slim and a plain tone edit|Pull the four files and read the XMP' 'First three carry Generated, Reconstructed and Reshaped true; the tone edit none; all open in the gallery.' 'Auto' 'B-28'
T 'N21' $a 'P2' 'Personal-use models switch' 'The setting that allows non-commercial models works and persists.' 'Editor AI models sheet.' 'Turn the switch on|Reopen the sheet|Read the rejected list text' 'The switch persists; the text explains it; nothing personal is listed because none are published.' 'Auto' 'B-32'
T 'N22' $a 'P1' 'Flat to standard LUT export' 'The Flat look can be inverted in any grading tool.' 'Settings.' 'Settings > Save Flat to standard LUT|Pull the .cube|Count the lines|Load it in an editor on a Flat clip' 'Valid header; 35937 data lines; the flat clip looks normal after the LUT.' 'Both' 'B-26'
T 'N23' $a 'P1' 'Extract contents and round trip' 'The extract names the build and each look real skin protection.' 'App installed.' 'Extract everything|Read buildCommit, apkSha256, looks[].lutSkin, the Bleach bypass skinException|Import the file' 'All fields present; import works.' 'Auto' 'B-02, B-03'
T 'N24' $a 'P2' 'Flat look label' 'The look is named Flat, not Log.' 'None.' 'Open the looks list|Open the Cinematic flat preset info' 'Label Flat; the preset still records HLG.' 'Auto' 'B-15'
T 'N25' $a 'P0' 'arm64-only build' 'Removing other ABIs must not break any native feature.' 'APK 147 MB build.' 'Use ML Kit faces, LiteRT AI, GPU looks, RAW, super-resolution|Read errors.log' 'No UnsatisfiedLinkError or missing library.' 'Auto' 'B-22'
T 'N26' $a 'P1' 'Error log after the batch' 'No avoidable errors remain.' 'Whole batch run.' 'Read errors.log|Group by message' 'No repeated entries; every remaining error is understood and noted.' 'Auto' 'B-11'
T 'N27' $a 'P0' 'RAW from all four lenses (after the lens-lock fix)' 'The DNG from each zoom pill comes from its own lens.' 'Lens-lock fix installed.' 'Daylight RAW at 0.6, 1, 3 and 5|Pull the DNGs|Read the EXIF focal length' 'Focal lengths differ per lens (about 2.2, 6.3, 9 and 15 mm).' 'Auto' 'B-09'

# ---------------------------------------------------------------- Photo capture
$a = 'Photo capture'
T 'C01' $a 'P0' 'Shooting modes' 'Auto, Photo, Video, Pro, Pro video and Beauty all work.' 'Camera open.' 'Select each mode|Wait for the preview|Capture' 'Each opens, previews and captures without error.' 'Auto' 'S3'
T 'C02' $a 'P0' 'Zoom pills and labels' 'Each pill says whether it is a lens or a crop.' 'Camera open.' 'Read the pill descriptions|Tap each pill|Read the status line' '0.6, 1, 3, 5 labelled lens; 2 and 10 labelled crop; status line names the lens in use.' 'Auto' 'S3.4'
T 'C03' $a 'P0' 'Lens lock follows the zoom' 'The locked lens must match the chosen pill.' 'Daylight RAW preset.' 'Shoot at each pill|Read EXIF focal length' 'Different lenses for 0.6, 1, 3, 5.' 'Auto' 'B-09'
T 'C04' $a 'P1' 'Ultra HDR per lens' 'Ultra HDR is saved where the lens supports it and the app says so elsewhere.' 'Auto HDR on.' 'Shoot on 0.6, 1, 3 and 5|Check the gain map|Read the on-screen note' 'Gain map on ultra-wide and where available; a clear note on lenses without it.' 'Auto' 'S15'
T 'C05' $a 'P0' 'Photo formats' 'JPEG, RAW and RAW+JPEG files are valid.' 'Camera open.' 'Shoot each format|Pull and open the files' 'DNG is 16-bit Bayer at 4080x3060; JPEG matches; both open.' 'Auto' 'S9'
T 'C06' $a 'P2' 'Aspect and megapixels' 'The chosen aspect and size are saved.' 'Camera open.' 'Choose 3:4, 9:16, 1:1, 16:9 and each listed size|Shoot|Read the pixel size' 'Saved size equals the choice.' 'Auto' 'S2'
T 'C07' $a 'P1' 'Manual ISO, shutter, EV' 'EXIF matches what was set.' 'Pro mode.' 'Set ISO, shutter and EV|Shoot|Read EXIF' 'Values match within one third of a stop.' 'Auto' 'S3.1'
T 'C08' $a 'P1' 'Manual focus and peaking' 'Focus moves and peaking helps.' 'Pro mode.' 'Drag the focus slider|Turn peaking on|Aim at a near and a far object' 'Focus changes; peaking highlights the in-focus edges.' 'Both' 'S3.3'
T 'C09' $a 'P1' 'White balance presets and lock' 'AWB presets change colour; lock holds it.' 'Pro mode.' 'Pick each preset|Lock|Change the light' 'Colour changes with the preset; locked colour does not follow the light.' 'Both' 'S3'
T 'C10' $a 'P2' 'Flash and torch' 'Flash modes fire as set.' 'Rear camera.' 'Set On, Off, Auto|Shoot in the dark|Turn the torch on' 'Fires only when set.' 'Both' 'S5'
T 'C11' $a 'P1' 'Timer, burst, volume keys' 'Timers and hold-to-burst fire.' 'Camera open.' 'Timer 2, 5, 10 s|Hold the shutter|Volume key as shutter' 'Each fires; burst up to 50 frames.' 'Auto' 'S4'
T 'C12' $a 'P1' 'Tap to focus and exposure lock' 'Touch focus and lock work with face detection.' 'Camera open.' 'Tap a subject|Long-press to lock|Aim at a face' 'Focus box; lock icon; face boxes.' 'Both' 'S3.3'
T 'C13' $a 'P2' 'Overlays' 'Grid, level, histogram and zebras draw correctly without lag.' 'Camera open.' 'Turn each on|Tilt the phone|Aim at clipped highlights' 'Overlays correct; viewfinder stays smooth.' 'Auto' 'S4.2'
T 'C14' $a 'P1' 'Front camera' 'Selfie mirroring, screen flash and presets work.' 'Front camera.' 'Switch camera|Shoot with mirror on and off|Use a Selfie preset' 'Mirror setting respected; skin natural.' 'Both' 'P'
T 'C15' $a 'P2' 'Location tags' 'GPS is written only when enabled.' 'Location permission.' 'Shoot with the setting on, then off|Read EXIF GPS' 'GPS present only when on.' 'Auto' 'S4'
T 'C16' $a 'P2' 'Motion photo and shutter sound' 'The video part plays; the sound follows the setting.' 'Settings.' 'Turn motion photo on|Shoot|Play it|Toggle the sound' 'Short video plays; sound as set.' 'Both' 'S4'
T 'C17' $a 'P1' 'Preset strip operations' 'Select, favourite, edit, save as new, revert and delete.' 'Camera open.' 'Long-press to favourite|Edit a built-in and save as new|Revert|Delete the copy' 'Each works; built-in ids never change.' 'Auto' 'S6'
T 'C18' $a 'P2' 'Focus enhancer' 'A close subject switches to the close-focus lens.' 'Focus enhancer Auto.' 'Move the phone to 6 cm from an object|Read the chip and status line' 'Close-up chip lights; status line names the lens.' 'Both' 'S3.4'
T 'C19' $a 'P2' 'Smart Auto suggestions' 'Night and Macro suggestions appear in the right light.' 'Auto mode.' 'Darken the room|Move close to an object' 'Suggestion chips appear; tapping applies the preset.' 'Both' 'S5'

# ---------------------------------------------------------------- Multi-frame
$a = 'Multi-frame'
T 'M01' $a 'P0' 'Smart photo' 'Four frames merged: less noise, more detail than one.' 'Daily, Smart chip.' 'Shoot static, then handheld|Compare with a single frame at 100 percent' 'Cleaner and sharper; saved within 25 s.' 'Both' 'S9'
T 'M02' $a 'P0' 'Night stack' 'Eight handheld or sixteen tripod frames merged.' 'Night stack preset.' 'Shoot a night street handheld, then on a tripod' 'Clean shadows; lights not blown; movement note when needed.' 'Both' 'S9'
T 'M03' $a 'P0' 'HDR merge' 'Three exposures merged.' 'HDR merge preset.' 'Shoot a backlit window scene' 'Window and room both kept; no halos.' 'Both' 'S9'
T 'M04' $a 'P0' 'Moving person' 'No ghost trails in Smart, Night or HDR.' 'Each mode.' 'Have a person walk through the frame|Shoot in each mode' 'One sharp person; no trail.' 'Both' 'S9.5'
T 'M05' $a 'P1' 'Difficult scenes' 'Foliage, water, traffic, signs, patterns, hair, flicker.' 'Smart and Night.' 'Shoot each scene|Compare with the best single frame' 'Never worse than the best single frame; no false detail.' 'Both' 'S9.5'
T 'M06' $a 'P2' 'Focus stack, long exposure, light trails, astro' 'Each time or focus stack saves a plausible result.' 'Tripod.' 'Run each mode' 'Plausible result saved; note on skipped frames.' 'Both' 'S9'
T 'M07' $a 'P2' 'Bracket, panorama, time-lapse, multi-exposure' 'Each special mode saves.' 'Camera open.' 'Run each|Pan slowly for the panorama' 'Each saves; panorama seam-free.' 'Both' 'S9'
T 'M08' $a 'P1' 'Out-of-memory path' 'A merge that runs out of memory still saves something.' 'Large frames.' 'Shoot Smart with the heap near full (open several heavy apps)|Read the result' 'Merged photo or the sharpest single frame saved with a note.' 'Auto' 'S16'

# ---------------------------------------------------------------- Video
$a = 'Video'
T 'V01' $a 'P0' 'Resolution and frame rate' 'Recorded size and rate match the label.' 'Video mode.' 'Record 5 s at each quality and rate|Pull the file|Read size and duration' '480p to 4K at 24, 30, 60 as offered; size matches.' 'Auto' 'S12.2'
T 'V02' $a 'P1' 'HLG 10-bit' 'HLG records and plays.' 'HDR video on.' 'Record with and without stabilisation|Play on the phone' 'Plays; HDR look on an HDR screen.' 'Both' 'S12'
T 'V03' $a 'P1' 'Stabilisation' 'Standard and Super steady while walking.' 'Video mode.' 'Walk while recording in each mode' 'Steady footage; front-camera notice shown.' 'You' 'S12'
T 'V04' $a 'P1' 'Slow motion' '120 and 240 fps really record at that rate.' 'Slow-mo presets.' 'Record|Check the frame count' 'Real rate; auto exposure.' 'Auto' 'S12'
T 'V05' $a 'P2' 'Pro video overlays' 'Shutter angle, zebras, false colour, scopes, frame lines.' 'Pro video.' 'Turn each on' 'Each overlay correct.' 'Both' 'S12'
T 'V06' $a 'P1' 'Audio' 'Levels, wind filter, voice isolation, external mic.' 'Microphone permission.' 'Record speech|Toggle the filters|Plug in a mic' 'Audio recorded without clipping.' 'Both' 'S12'
T 'V07' $a 'P2' 'Dual, snapshots, time-lapse' 'Special video modes save and play.' 'Video mode.' 'Record each' 'Each saves and plays.' 'Both' 'S12'
T 'V08' $a 'P1' 'Codec, transfer, bitrate' 'The file says what the label says.' 'FFmpeg saved from the browser.' 'ffprobe the file' 'Codec, profile, transfer (HLG = arib-std-b67) and bitrate as labelled.' 'You' 'S12.2'
T 'V09' $a 'P2' 'Ten minutes continuous' 'No dropped frames or forced stop.' 'Room temperature.' 'Record 10 minutes at 4K30' 'Completes; thermal notice only if hot.' 'You' 'S15'
T 'V10' $a 'P1' 'Fallback warning in video' 'The 60 to 30 fallback is announced.' 'A failing 60 fps session.' 'Select the preset|Read the warning' 'Warning shown before recording.' 'Both' 'B-12'

# ---------------------------------------------------------------- Editor
$a = 'Editor'
T 'E01' $a 'P0' 'Light tools' 'Exposure, Brightness, Contrast, Highlights, Shadows, Whites, Blacks.' 'Photo open.' 'Move each slider through its range' 'Smooth; Highlights recovers sky; Shadows without halos.' 'Auto' 'S11.1'
T 'E02' $a 'P0' 'Colour tools' 'Temperature, Tint, Vibrance, Saturation.' 'Photo open.' 'Move each slider' 'Vibrance protects skin; no clipping.' 'Auto' 'S11.2'
T 'E03' $a 'P1' 'Develop sliders' 'Colour mix, grading, black and white mixer.' 'Photo open.' 'Move each hue band|Use the three-way grading|Use B&W' 'Each changes only its range.' 'Auto' 'S11'
T 'E04' $a 'P0' 'Detail tools' 'Texture, Clarity, Dehaze, Sharpen, Noise, Colour noise, Vignette, Grain.' 'Photo open.' 'Apply each at default and maximum' 'No halos; skin not plastic.' 'Auto' 'S11.4'
T 'E05' $a 'P1' 'Auto and Enhance' 'One-tap improvements.' 'Photo open.' 'Tap Auto then Enhance' 'Sensible and reversible.' 'Auto' 'S11'
T 'E06' $a 'P1' 'Tool masks' 'Whole photo, Faces only, All but faces, brush and eraser.' 'Portrait photo.' 'Apply a tool with each mask|Paint and erase' 'Clean mask boundaries at 100 percent.' 'Both' 'S11.6'
T 'E07' $a 'P0' 'Undo, redo, history, compare' 'Editing is reversible and deterministic.' 'Several edits.' 'Undo all|Redo all|Open history|Use split and side-by-side' 'Identical results each time.' 'Auto' 'S11.7'
T 'E08' $a 'P1' 'Preview equals export' 'The saved copy matches the preview.' 'Several edits.' 'Zoom to 100 percent|Save|Compare crops' 'Identical.' 'Auto' 'S11.7'
T 'E09' $a 'P0' 'Save as copy' 'A new file is written and the original is untouched.' 'Edited photo.' 'Save|Compare original timestamp and bytes' 'Original unchanged; EXIF date, camera and location kept.' 'Auto' 'S15.2'
T 'E10' $a 'P1' 'Interrupted save' 'No half-written gallery entry.' 'Large photo.' 'Start a save|Press Home or kill the app|Check the gallery' 'No partial or duplicate file.' 'Auto' 'S15.2'
T 'E11' $a 'P1' 'Very large image' '50 MP and larger.' 'A large photo.' 'Open it' 'Opens, or refuses with a clear message; no crash.' 'Auto' 'S15'
T 'E12' $a 'P1' 'AI models' 'Download, run and delete.' 'Network on.' 'Download denoise|Run AI denoise|Run AI 2x|Run AI eraser|Delete a model' 'Each runs with progress; delete frees space.' 'Auto' 'S11.7'
T 'E13' $a 'P1' 'AI denoise quality' 'Noise down, texture kept.' 'Noisy night photo.' 'Run AI denoise at 80|Compare skin, hair, foliage' 'Cleaner; no waxy skin; no smeared detail.' 'Both' 'S10.1'

# ---------------------------------------------------------------- Lab, data, reliability, performance
$a = 'Camera Lab and data'
T 'K01' $a 'P1' 'Device probe' 'The hardware probe runs and writes its files.' 'Camera Lab.' 'Run probe' 'device_profile.json and FEATURE_MATRIX.md written.' 'Auto' 'S2.1'
T 'K02' $a 'P2' 'NR benchmark, lens consistency, vendor lab' 'The other benches finish.' 'Steady scene.' 'Run each' 'Reports written and shareable.' 'Both' 'S17'
T 'K03' $a 'P2' 'Compare with another camera' 'Two photos are measured and shown side by side.' 'Two photos of one scene.' 'Pick both|Compare' 'Table of measures and 100 percent crops.' 'Both' 'S17'
T 'K04' $a 'P1' 'Backup and restore' 'Archive restores presets, edits and settings.' 'Some edits.' 'Make a backup|Clear data or use another install|Restore' 'Everything returns.' 'Auto' 'S15'
T 'K05' $a 'P0' 'Import and export' 'Valid files import; broken files are refused without damage.' 'Presets exist.' 'Export all|Import it|Import a corrupted file' 'Valid imports; broken file refused, library unchanged.' 'Auto' 'S5.1'
T 'K06' $a 'P2' 'QR and Lightroom import' 'Preset sharing and XMP import.' 'A Lightroom XMP file.' 'Export a QR|Scan it|Import the XMP' 'Preset arrives; notes list unsupported fields.' 'Both' 'S5'
T 'K07' $a 'P2' 'Reset built-in presets' 'Edits to built-ins are undone, own presets kept.' 'An edited built-in.' 'Reset|Check' 'Built-ins restored; own presets stay.' 'Auto' 'S5.1'
T 'K08' $a 'P2' 'Error report' 'The diagnostics report is complete.' 'Some errors logged.' 'Share error report' 'Report has errors, events and settings.' 'Auto' 'S15'
$a = 'Reliability'
T 'R01' $a 'P0' 'Leave the app during a merge' 'Work is not lost.' 'Smart or Night.' 'Shoot|Press Home|Return' 'Merge finishes or a single frame is saved.' 'Both' 'S15'
T 'R02' $a 'P1' 'Rotation, split screen, lock screen' 'The camera recovers.' 'Camera open.' 'Rotate|Split screen|Lock and unlock' 'Preview returns.' 'Auto' 'S15'
T 'R03' $a 'P1' 'Low storage' 'The app warns before a large capture.' 'Fill the storage.' 'Try a RAW burst' 'Clear message; no corrupt file.' 'Both' 'S15'
T 'R04' $a 'P1' 'Heat' 'Processing adapts to heat.' 'After 10 minutes of video.' 'Run merges' 'Thermal notice; reduced work.' 'You' 'S15'
T 'R05' $a 'P0' 'Kill and reopen' 'No corrupt entry after a kill during capture.' 'Capture running.' 'Force-stop mid-capture|Reopen' 'No corrupt gallery entry; session restored.' 'Auto' 'S15.2'
T 'R06' $a 'P2' 'Camera used by another app' 'The app explains and recovers.' 'Another camera app.' 'Open the other app first|Open PresetCam' 'Clear message; recovers.' 'Both' 'S15'
T 'R07' $a 'P1' 'Thirty captures in a row' 'No memory or speed decay.' 'Daily.' 'Take 30 photos|Watch memory and fps' 'Steady memory; steady viewfinder.' 'Auto' 'S15'
$a = 'Performance'
T 'F01' $a 'P1' 'Viewfinder frame rate' 'Smooth preview with look and histogram.' 'Look on.' 'Run 60 s|Read the perf counters' '30 fps or more.' 'Auto' 'S16.1'
T 'F02' $a 'P1' 'Shutter lag' 'Press to capture.' 'Daily.' 'Time press to capture' '300 ms or less (150 ms in Speed priority).' 'Auto' 'S16.1'
T 'F03' $a 'P2' 'Shot to shot' 'Time between photos.' 'Daily.' 'Take 10 photos in a row' '500 ms or less.' 'Auto' 'S16.1'
T 'F04' $a 'P1' 'Smart merge time' 'Four frames merged and saved.' 'Daily + Smart.' 'Read SMART timings' '25 s or less today; 2.5 s needs the P010 path.' 'Auto' 'S16.1'
T 'F05' $a 'P1' 'Night stack time' 'Eight handheld frames.' 'Night stack.' 'Read timings' '5 s after the last frame (goal).' 'Auto' 'S16.1'
T 'F06' $a 'P2' 'Slider response' 'Editor preview speed.' 'Editor.' 'Drag sliders' '50 ms or less.' 'Auto' 'S16.1'
T 'F07' $a 'P2' 'Full-size export' '12.5 MP, no AI.' 'Editor.' 'Save' '2 s or less.' 'Auto' 'S16.1'
T 'F08' $a 'P2' 'AI denoise time' 'The estimate shown matches reality.' 'Model installed.' 'Read the estimate|Run' 'Within 30 percent.' 'Auto' 'S16.1'
T 'F09' $a 'P0' 'Peak memory' 'No out-of-memory in any mode.' 'All modes.' 'Run each mode|Read errors.log' 'No OOM; heap under 512 MB.' 'Auto' 'S16.1'

# ---------------------------------------------------------------- Generated families
$a = 'Preset'
$presets = @(
 @('Daily','neutral look; 1x lens says it gives a standard JPEG'), @('Daylight RAW','DNG plus JPEG pair; auto white balance'), @('Portrait 3x','3x lens (after fix); faces natural'),
 @('Night','vendor Night extension; strength slider works'), @('Tripod night RAW','16 frames; merged DNG kept; 2 s timer'), @('Action','1/1000 s; ISO rises rather than blur'),
 @('Zoom 5x','5x lens (after fix); Ultra HDR note'), @('Video 4K30','records 4K at 30 fps'), @('Golden hour','no orange skin'), @('Landscape','hyperfocal focus; highlights protected'),
 @('Architecture 0.6x','ultra-wide; lines straight; distortion low'), @('Portrait 3x warm','3x lens; warm film look'), @('Food','2x crop labelled; colours restrained'),
 @('Close-up / macro','switches to the close-focus lens'), @('Concert','2x crop; -2/3 EV; 1/250 s'), @('Kids & pets','1/320 s; speed priority'), @('Night city','highlight priority active'),
 @('Selfie natural','front camera; skin natural'), @('Selfie bright','background not clipped'), @('Selfie warm glow','warmth restrained; skin protected'), @('Selfie portrait','hair and glasses edges clean'),
 @('Selfie beauty','retouch reversible; geometry zero'), @('Selfie night','honest low-light limits'), @('Reels 1080p','size, fps, audio as labelled'), @('Vlog selfie','front stabilisation warning'),
 @('Cinematic 24','24 fps; 1/48 s'), @('Cinematic flat','records HLG; flat look'), @('Cinematic night','white balance fits mixed light'), @('Smooth 60','60 fps or a clear fallback warning'),
 @('Slow-mo 240','recorded rate really 240'), @('Slow-mo 120','recorded rate really 120'), @('Beauty portrait','retouch reversible; original kept'), @('Vivid everyday','no clipping; skin held'),
 @('True tone','neutrals neutral'), @('Mono street','channel-aware black and white'), @('Film 400','film tones; restrained grain'), @('Vivid','gamut and clipping protected'), @('Muted fade','tonal separation kept'),
 @('Selfie B&W','skin and background separate'), @('Cinematic B&W','noise and grain steady'), @('Cinematic film','grain does not flicker'), @('HDR 60','HLG; plays on SDR and HDR screens'),
 @('Vlog walk','stabilisation while walking'), @('Moon','dark-sky warning; craters not clipped (tripod, real moon)'), @('Sport 5x','5x lens (after fix); burst'), @('Street zone focus','fixed 3 m with approximate note'),
 @('Backlit portrait','face exposed; sky kept'), @('Snow & beach','+2/3 EV; no grey snow'), @('Smart photo','merge runs; note if movement'), @('Night stack','merge runs; note if movement'), @('HDR merge','merge runs; no halos')
)
$i = 0
foreach ($p in $presets) {
    $i++
    T ('P{0:00}' -f $i) $a 'P1' ('Preset: ' + $p[0]) ('Shoot one photo or a short clip with the ' + $p[0] + ' preset and check it does what it promises.') 'Camera running.' 'Select the preset from the strip (All list)|Read the warnings and the status line|Shoot one photo or 10 s of video|Pull the file and read EXIF and size|Open it' ('Lens in use is the one promised; exposure fits the subject or the deliberate offset is explained; warnings match the saved result; file opens upright. Specific: ' + $p[1] + '.') 'Both' 'S7'
}
$a = 'Look'
$looks = 'Original','Natural','Rich contrast','Bright & airy','Warm film','Cool','Matte fade','Teal & orange','Night tungsten','Golden hour','Flat','Fresh food','Soft pastel','Tungsten cinema','Bleach bypass','Mono red filter','Toned mono','Vivid pop','True tone','Soft glow'
$i = 0
foreach ($l in $looks) {
    $i++
    T ('L{0:00}' -f $i) $a 'P1' ('Look: ' + $l) ('Apply the ' + $l + ' look to a test photo and to live view.') 'A test photo with a face, foliage, sky and a neutral patch.' 'Select the look|Compare with Natural at fit and 100 percent|Check skin and neutrals|Compare live view with the saved photo' 'Distinct from Natural (Original and Natural unchanged); no clipping Natural lacks; skin hue moves at most 5 degrees; live view equals the saved photo.' 'Both' 'S8'
}
T 'L21' $a 'P0' 'Skin tones under every hue-shifting look' 'Ten skin tones under warm, cool and mixed light must stay natural.' 'Photos or models of a range of skin tones.' 'Apply each hue-shifting look|Measure the skin hue shift|Look for orange, grey or green faces' 'Hue moves at most 5 degrees; chroma stays 0.85 to 1.18 of the original.' 'You' 'B-04'
T 'L22' $a 'P1' 'Look strength 0 to 150 percent' 'Skin never gets more than the designed look above 100 percent.' 'Any look.' 'Set 50, 100, 150 percent|Compare skin' 'Skin identical at 100 and 150.' 'Auto' 'S8'
$a = 'Portrait tool'
$tools = 'Smooth','Acne','Skin tone','Redness','Dark circles','Whiten','Eyes','Eye size','Slim','Face light','Contour','Retouch (one tap)','Makeup','Teeth fix','Hair','Firm','Chin','Nose','Volume','Head','Body slim'
$i = 0
foreach ($t in $tools) {
    $i++
    T ('G{0:00}' -f $i) $a 'P1' ('Portrait tool: ' + $t) ('Apply the ' + $t + ' tool in Auto and Manual mode on a face photo and a group photo.') 'A portrait photo with faces found.' 'Open the tool|Apply in Auto at default|Apply in Manual by painting|Zoom to 100 percent|Undo' 'Natural result; pores and hair texture kept; identity unchanged; no halo at hair or glasses; geometry tools start at zero.' 'Both' 'S11.6'
}
$a = 'Setting'
$settings = 'sharpening','noiseReduction','autoLensSwitching','capturePriority','autoHdr','ultraHdrPriority','gradeVendorPhotos','looksKeepUltraHdr','videoStabilization','hdrVideo','grid','flash','protectSkinTones','antiBanding','haptics','photoAspect','photoMegapixels','volumeKeys','burstOnHold','quickShutter','focusFirst','autoIsoMax','autoSlowestShutter','shutterSound','mirrorSelfies','keepRetouchOriginal','locationTags','focusEnhancer','showLevel','showHistogram','floatingShutter','motionPhoto','palmShutter','voiceShutter'
$i = 0
foreach ($s in $settings) {
    $i++
    T ('ST{0:00}' -f $i) $a 'P2' ('Setting: ' + $s) ('The ' + $s + ' setting changes behaviour as its description says.') 'Settings open.' 'Read the description|Change the value|Use the camera to see the effect|Restart the app|Read the value in Extract' 'The effect matches the description; the value survives a restart and appears in Extract.' 'Both' 'S5'
}
$a = 'Comparison'
$scenes = 'Daylight portrait','Shade portrait','Tungsten indoor portrait','Mixed-light portrait','Backlit portrait','Dark skin, warm and cool light','Light skin, warm and cool light','Moving child or pet','Fast action','Concert with stage lights','Night street with neon','Tripod night landscape','High-dynamic-range landscape','Architecture with straight lines','Ultra-wide close foreground','Food with mixed colours','Fine hair, fabric and foliage','Moon against dark sky','Reflections and water','Low-light selfie'
$i = 0
foreach ($sc in $scenes) {
    $i++
    T ('Q{0:00}' -f $i) $a 'P1' ('Against Samsung Camera: ' + $sc) ('Shoot ' + $sc + ' with PresetCam and with Samsung Camera on the same lens from the same spot, seconds apart.') 'Both apps at 12 MP; phone steady where possible.' 'Shoot with Samsung Camera|Shoot with PresetCam (Daily, and the best matching preset)|Pull both|View at fit-to-screen and at 100 percent|Compare noise, detail, colour, highlights, skin' 'PresetCam equal or better on detail, colour accuracy and highlights, with no visible artefacts. Note where it is worse.' 'You' 'B-31'
}

# ---------------------------------------------------------------- Results already known from the phone
function Res([string]$Id, [string]$Status, [string]$Actual, [string]$Remarks, [string]$Evidence, [string]$Build) {
    $r = $rows | Where-Object { $_.ID -eq $Id }
    if (-not $r) { throw "unknown case $Id" }
    $r.Status = $Status; $r.'Actual result' = $Actual; $r.Remarks = $Remarks; $r.Evidence = $Evidence
    $r.'Tested on' = '2026-12-21'; $r.Build = $Build
}
Res 'S01' 'Pass' 'adb install -r reported Success; presets and settings were still present.' 'Install over the old build keeps data.' 'adb output' '2db4fd9'
Res 'S03' 'Partial' 'App launched and the camera ran without a crash.' 'Permissions were already granted, so the first-run prompts were not exercised.' 'UI dump' '2db4fd9'
Res 'N01' 'Fail' 'Merge took 121.6 s: align 99.5 s, splat 21.7 s. Photo 5774x4330. No out-of-memory.' 'Too slow. Fix committed (align at half resolution, frames aligned in parallel). Retest after install.' 'events.log SMART timings' '2db4fd9'
Res 'N07' 'Partial' 'P010, YUV and RAW: 8 of 8 frames at 4080x3060, 21.0, 21.1 and 23.9 fps, noise profile in every format.' 'First run only; the second run for repeatability is still to do.' 'BURST_FORMATS.md' 'c0aff3e'
Res 'N09' 'Partial' 'Log shows: Read-back Daily: as planned.' 'The XMP block in the saved file and the Ultra HDR case were not checked yet.' 'events.log' '2db4fd9'
Res 'N25' 'Partial' 'Camera, merges, RAW, GPU looks and the editor ran; APK is 147 MB (was 282 MB).' 'ML Kit faces and LiteRT AI were not exercised yet.' 'adb install output; UI' '2db4fd9'
Res 'N26' 'Partial' '56 of 68 old errors were harmless superseded requests; the new build logs them as info.' 'Remaining errors still to read after the full batch. The 4 out-of-memory errors date from 18 December (older build).' 'errors.log' '2db4fd9'
Res 'C02' 'Pass' 'Pill descriptions: 0.6, 1, 3, 5 are lens; 2 and 10 are crop of the 1x and 5x lens.' '' 'UI dump' 'c0aff3e'
Res 'C03' 'Fail' 'Daylight RAW preset (1x lens locked): DNG focal length 2.2 mm at 0.6, 6.3 mm at 1, 3 and 5.' 'The 3x and 5x DNGs come from the main sensor although the pills say lens. Needs the lens-lock fix.' 'DNG tag 37386 (focal length)' 'c0aff3e'
Res 'C04' 'Partial' 'On screen: the 1x lens cannot save Ultra HDR; the lens comes first, so the photo is a standard JPEG.' 'Other lenses and the gain map itself were not checked.' 'UI dump' 'c0aff3e'
Res 'C05' 'Pass' 'Daylight RAW: DNG of 24,999,544 bytes (4080x3060, 16-bit) plus JPEG for each shot.' 'Valid size and focal length readable; other presets not checked.' 'adb ls and DNG header' 'c0aff3e'
Res 'M01' 'Partial' 'Smart merge of 4 frames saved a photo with super-resolution on; no out-of-memory.' 'Normal Smart (switch off), quality and handheld not yet compared.' 'events.log' '2db4fd9'

$rows | Export-Csv -Path $csv -NoTypeInformation -Encoding UTF8
"$($rows.Count) test cases written to docs/test-cases.csv"
& (Join-Path $PSScriptRoot 'Build-Report.ps1')

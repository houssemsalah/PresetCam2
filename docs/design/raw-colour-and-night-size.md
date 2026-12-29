# RAW colour on every lens and full-size tripod night JPEG (ledger IQ1, IQ4)

Image reviewer's baseline on the 1.23.24 phone run (SM-S938B, run 20261225_202200,
`iq-review/baseline-1.23.24.md`): IQ1 "5x RAW HDR swaps red and blue" (CAM-RAWZ-02, the yellow
bottle came out light blue) and IQ4 "Tripod night RAW JPEG saved at 3.1 MP" (PRE-SHOT-05, 1530 × 2040
next to a 12.5 MP DNG).

## IQ1: each DNG now describes the lens that took it

### Evidence

- CAM-RAWZ-02 (RAW HDR, 5x, "Lens 7", "Saved as RAW_JPEG", "RAW HDR 8 frames"): every hue is
  mirrored, not just cast. Yellow bottle → light blue, cyan box → yellow, red bag → blue, the blue
  "Nihel" oval → red-brown. CAM-RAWZ-01 at 3x fell back to the JPEG Smart stack ("Saved as JPEG"),
  and RAW HDR at 1x (lens 5) is right, so only the developed RAW of a non-main lens is wrong.
- The phone's DNGs all carry the same description whichever lens took them. PRE-SHOT-02 / 05 (1x),
  PRE-SHOT-15 (2x, main crop) and PRE-SHOT-11 (0.6x: its JPEG has focal length 2.2 mm, the ultra-wide)
  all say CFAPattern GBRG with ColorMatrix1 = [0.792, -0.1777, -0.1279, …], ColorMatrix2 =
  [1.7236, -1.0312, …], ForwardMatrix1 = [0.6182, 0.1299, …], illuminants 21 / 17. A different
  sensor with the main sensor's matrices to four digits can only mean the file is described from
  the logical camera.
- Reproduced on a real phone file: PRE-SHOT-02's DNG with its CFAPattern relabelled GBRG → GRBG
  develops exactly like CAM-RAWZ-02 (yellow bottle light blue, cyan box yellow, red bag blue).

### Root cause

Lumora opens the logical back camera and picks a lens with
`Camera2Interop.setPhysicalCameraId` (`CameraEngine.bind`, the `lockedLensId` lines). CameraX writes
each DNG with `DngCreator(characteristics, result)` using the characteristics of the camera it
opened, the logical one, so CFAPattern, ColorMatrix1/2, ForwardMatrix1/2, CameraCalibration1/2 and
the illuminants are the main sensor's for every lens, and DngCreator places the lens shading maps
(OpcodeList2 GainMaps) and the NoiseProfile planes by that claimed layout. On a lens whose 2×2
layout is the R/B mirror of the main sensor's (GRBG vs GBRG), every reader of the file, Lumora's
RawMerge and RawDevelop, Lightroom, the gallery, reads red photosites as blue and blue as red.
The white balance gains, indexed by colour, then land on the wrong photosites too, which is why the
5x photo also carries a cast. The matrices are wrong on every non-main lens even where the layout
matches (0.6x, 3x): smaller colour errors, same cause.

### Change

- `domain/raw/DngSensorPatch.kt` (pure Kotlin, unit tested): from the first 256 KB of a DNG and the
  physical sensor's own description, plans in-place writes. Only tags that already exist with the
  same type and count are rewritten, so the file keeps its size and every offset; pixels are never
  touched. When the layout differs: CFAPattern, each GainMap moved to the photosite of its colour
  (greens keep their row, as Camera2's R / G_even / G_odd / B order defines), NoiseProfile planes
  re-picked from the positions that really carry each colour. Always: the lens's own ColorMatrix,
  ForwardMatrix, CameraCalibration and illuminants (one calibration → both slots, so no reader
  interpolates towards another sensor's matrix; a lens that lists no matrix keeps the file's, since
  half a calibration is worse). If the shading maps can't be read in the header the plan is refused:
  a layout fixed under maps left on the wrong photosites would shade one colour with another's falloff.
- `camera/DngLensFix.kt`: reads each physical lens's `SENSOR_INFO_COLOR_FILTER_ARRANGEMENT`, colour
  transforms, forward matrices, calibration transforms and reference illuminants once (cached), and
  applies the plan to a saved DNG (cache file or MediaStore entry) with positional writes.
- `CameraEngine.TimedCallback` remembers the lens streaming at the shutter press (the locked lens,
  else `LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID` of the latest result) and fixes each saved DNG in
  `onImageSaved`, before `onSaved` hands it to anyone. So the gallery DNG (Pro RAW), the RAW HDR and
  night bursts, their merges (RawMerge keeps the reference file's tags) and the developed JPEGs all
  agree. One log line per lens and app run: `DNG from lens 7: layout GBRG -> GRBG, lens's own …`.
- Measured on a real phone DNG: the writes sit at offsets 270, 25 920 and 28 848, far inside the
  256 KB read; a GRBG relabel and its fix round-trip to the identical file bytes.

### Rejected alternatives

- Swap R and B inside RawDevelop for lens 7: fixes one reader, leaves the gallery DNG wrong in every
  other app, and hard-codes one phone.
- Open the physical camera directly instead of the logical one for RAW: loses the logical camera's
  zoom and 3A hand-off, rebinds on every lens change, and a phone need not expose its physical lenses
  as cameras that can be opened on their own.
- Write our own DNG instead of CameraX's: a large new writer for the same tags; patching the few
  wrong values in place keeps CameraX's tested output and costs a 256 KB read per file.
- Fix only CFAPattern: the 5x would still develop with the main sensor's matrices, and the lens
  shading maps would shade red photosites with the blue falloff (colour vignetting).

## IQ4: tripod night JPEG at the lens's full size

### Evidence

PRE-SHOT-05 (Tripod night RAW, lens 5, "Saved as RAW_JPEG", NIGHT 16 frames): JPEG 1530 × 2040
(3.12 MP), DNG 4080 × 3060; log "[Stack] NIGHT merges at 1/2 size: 317 MB free is not enough for full
size", "Merged at 1/2 size: not enough memory for full size".

### Root cause

A RAW night stack merged twice: the 16 DNGs into the gallery DNG (RawMerge), then the 16 camera
JPEGs again for the JPEG. `captureRawBurst` read every JPEG frame into the heap (16 compressed frames
held through the RAW merge), and the JPEG stack's memory plan needs seven full planes
(`StackPipeline.peakPlanes`: 333 MB at 12.5 MP). With 317 MB free `MemoryBudget.plan` chose half
size per side, so the JPEG came out at a quarter of the sensor's pixels.

### Change

- The JPEG of a merged RAW night stack is now the merged DNG developed at the sensor's full size by
  RawDevelop, as RAW HDR does and as Expert RAW / ProRAW render their photo from the merged RAW:
  one merge, the same picture in both files, all 16 frames of light in the JPEG
  (`CameraEngine.developRawNight`, decision in `domain/raw/RawNightRender.kt`). Measured on the
  phone's own merged DNG (PRE-SHOT-05): 4080 × 3060 → 3060 × 4080 upright, develops in a 200 MB heap
  and not in 170 MB, so `DEVELOP_PEAK_PLANES` = 4 (200 MB) against the JPEG stack's 333 MB. Side by
  side with the 3.1 MP JPEG the tone and colour match; the new file has four times the pixels.
- The JPEG frames of a RAW burst stay in cache files (`StackProcessor.Shot.inFile`) and are read
  only if the JPEG stack is still needed, so the fallback also gets the heap that 16 frames took.
  They are deleted when the photo is saved, and also when the burst is cancelled or fails midway.
- Fallback order: develop fails (out of memory, unreadable, not written) → the JPEG frames are merged
  as before → the DNG alone with a note. Only the NIGHT stack takes this path: Smart bursts are short
  and fit, and the time stacks (long exposure, light trails, astro) blend motion by design, which the
  RAW merge rejects.

### Rejected alternatives

- Only free memory (file-backed frames) and keep merging the JPEGs: 317 MB plus the frames' bytes is
  still at the edge of 333 MB plus the 48 MB reserve; it would pass or fall to half size depending on
  what else the heap held, and still merge the scene twice.
- Merge the JPEGs in tiles to fit: a new code path for a second merge whose result the DNG already
  holds, with tile seams the reviewer already flagged in Night.
- Lower the JPEG stack's planes: the seven planes are the merge's working set; cutting them changes
  every night photo, not just this one.

## Tests (fail on the old code)

- `DngSensorPatchTest`: files built the way DngCreator writes them (claimed layout, shading maps
  placed for it, noise planes picked by it). The 5x yellow bottle develops blue above red unpatched and
  matches a correctly written file within 2 levels patched; every pair of the four Bayer layouts
  (claimed × real) develops like a correct file within 3 levels, and visibly wrong (> 30) unpatched;
  shading maps move with their colour, greens keep their row; noise planes follow; the lens's own
  calibration replaces the main sensor's; one calibration fills both slots; the main lens's own file
  and a patched file need nothing; size and pixels unchanged, little and big endian; a header cut
  anywhere gives the whole plan or none (fails without the shading-map guard: "cut at 316: layout
  fixed without its maps"); a merged burst keeps the lens's layout and develops yellow.
- `RawNightRenderTest`: the old JPEG-stack plan at the phone's heap is half size (the 3.1 MP photo);
  the merged RAW develop fits at full size in that heap and in 250 MB; only a merged NIGHT stack takes
  the RAW path; an 8-frame night burst merged and developed is full size, upright and has under 0.6×
  the noise of one frame.

## Only the phone can confirm

- The 5x (and 3x, 0.6x) RAW HDR and Pro RAW colours: the log line `DNG from lens 7: layout … -> …`
  must appear, and the yellow bottle must be yellow at 5x in RAW HDR and in the gallery DNG opened in
  Lightroom. If lens 7's arrangement turns out to equal the logical camera's, the line will say so
  and the cause is elsewhere (then the capture result's colour data for the physical stream).
- Tripod night RAW: JPEG 3060 × 4080 next to the DNG, log `NIGHT RAW: 16 frames … developed
  3060x4080`, and the time from shutter to saved (develop ~6 s on a desktop JVM, ~5 s for the old
  half-size JPEG merge).
- The callback does the 256 KB read and a few small writes on the main thread; expected under 2 ms
  per DNG from the page cache.

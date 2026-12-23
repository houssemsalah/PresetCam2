# Photo editor (0.11.0)

Settings > Editing > Photo editor. Edits a copy of a photo; the original file is never written.

## 0.11.0: rebuilt on the BeautyPlus model

- **Layout:** light screen. Top bar with back, open another photo and a Save pill. The photo fills the
  middle; undo/redo sit bottom-left, split view and hold-to-compare bottom-right. Underneath, a row of
  tool icons and three tabs: Portrait, Adjust, AI.
- **A tool is a live session:** tapping a tool opens it over the photo without adding it to the recipe.
  The slider re-renders only that tool (the committed edits are cached). ✓ adds it as one undo step,
  ✕ throws it away. While a tool is open, undo/redo step through its brush strokes.
- **Auto and Manual:** Auto finds the face and applies the tool where it belongs. Manual is a brush:
  paint where the edit should go, switch to the eraser to take some back, and set the brush size.
  Strokes are kept in original-photo pixels, so they line up at any zoom and at full size on save.
  With no face found, face tools open in Manual so they still work.
- **Portrait tools:** Smooth, Acne, Skin tone, Redness, Dark circles, Whiten, Eyes, Eye size, Slim,
  Face light, Contour. Painted skin tools are gated by skin likelihood so a stroke that spills onto
  hair or clothes does little there. Slim in Manual is a push (liquify): drag from an edge inward.
- **Adjust tools:** Brightness, Contrast, Highlights, Shadows, Saturation, Warmth, Tint (all −100 to
  +100) and Sharpen. Each works on the whole photo or, in Manual, only where painted. Highlights and
  shadows move only their end of the tone range; a channel pushed past white fades to white instead of
  clipping to a colour cast.
- **Compare:** split view with a draggable line (Before left, After right), or hold the compare button
  to see the original.
- **Zoom:** pinch to zoom up to 8x and two-finger pan. From 2x the visible part is rendered again from
  the full-size photo, so brushing on skin detail is sharp.

## Earlier: A1 engine

- **Engine:** every render replays the edit recipe from the untouched original, so undo/redo is exact.
  AI results are cached per recipe so moving a later slider does not re-run the model.
- **Tools:** AI denoise, AI 2x detail, Smooth skin (keeps texture), Blemishes, Redness, Dark circles,
  Eyes, Teeth, Face light, Contour. Each has an intensity slider (0–100), undo/redo, hold-to-compare
  and a 100% detail view. AI tools can be limited to faces or to everything but faces.
- **Face identity:** portrait tools change only tone and colour inside face masks; none moves a pixel.
  After an AI step faces are detected again and compared with the original (feature positions and
  face proportions, normalised by face width). Over 3.5% movement or 3% change in proportions and
  the step is thrown away.
- **Fidelity check:** after an AI step, 8×8 block averages of the result are compared with the photo.
  A mean error over 1.5%, any block over 12% or a colour shift over 0.8% means the model invented
  or shifted something, and the step is thrown away.
- **Memory gate:** a step runs only if the phone has at least 6 GB RAM and the peak estimate of the
  save (full photo and its copy, output and its developed copy, model, tile tensors, 600 MB margin)
  fits in available memory. There is no size cap of PresetCam's own (1.16.3): only a JPEG's 65,535
  pixel side and Android's one-bitmap limit (about 536 MP) refuse an upscale. Crop and rotate of a
  photo too big for the Java heap runs in bands from native memory. The editor says why when it refuses.
- **Tiling:** models run on overlapping tiles (pad and keep the core), streamed straight into the
  output, so a 12 MP photo upscaled to 48 MP never needs a 48 MP float buffer.
- **Runtime:** TensorFlow Lite 2.17 (Apache 2.0), GPU delegate first, CPU fallback, all on one thread.
- **Saving:** a new JPEG (quality 95) in Pictures/PresetCam named `PC_EDIT_…`, with the original's date,
  camera, exposure and location EXIF. A JSON report of each save (steps, timings, checks, backend) is
  kept in the app's files under `edits/` for the comparison bench.

## Models

None are bundled. The app reads `manifest.json` from the `models` release of the public PresetCam2
repository and downloads models on demand into app storage that is not backed up.

The app accepts a model only if:
- its licence is Apache-2.0, MIT, BSD-2-Clause or BSD-3-Clause (no CodeFormer, GFPGAN weights or any
  non-commercial model);
- it is served over HTTPS from github.com or GitHub's release-asset hosts;
- it is at most 400 MB and its SHA-256 matches after download (resumable).

Manifest format (`manifest.json`, schema 1):

```json
{
  "schema": 1,
  "models": [
    {
      "id": "nafnet-sidd-denoise",
      "task": "denoise",
      "name": "NAFNet denoise",
      "version": "1",
      "url": "https://github.com/houssemsalah/PresetCam2/releases/download/models/nafnet-sidd-denoise-1.tflite",
      "sha256": "<64 lower-case hex>",
      "sizeBytes": 0,
      "licence": "MIT",
      "source": "https://github.com/megvii-research/NAFNet",
      "tile": 256,
      "pad": 16,
      "minRamMb": 6144
    }
  ]
}
```

`task` is `denoise`, `super_resolution_2x` or `super_resolution_4x`. Inputs and outputs are float32
RGB in 0..1, NHWC or NCHW, fixed tile size.

Candidates for A2 (converted with ai-edge-torch by a separate workflow in this repository, then benchmarked on
the S25 Ultra before one is chosen): Real-ESRGAN x2plus (BSD-3-Clause), NAFNet SIDD (MIT), SCUNet
(Apache-2.0).

Until that release exists the editor shows "No models are published yet"; portrait tools work.

## Acceptance criteria (against Galaxy AI on the S25 Ultra)

An AI tool ships only if, on the shooting list below, it meets all of these. Otherwise it is held back
and the report says so.

| Check | Bar |
|---|---|
| Colour shift vs original (`ai_compare.py`) | ≤ Samsung's, and ≤ 0.004 |
| Structure change | ≤ 0.002 (nothing invented or moved) |
| Denoise: noise in flat areas | ≤ Samsung's, with detail ≥ 90% of Samsung's |
| 2x detail: detail | ≥ Samsung's, with no halos or repeated textures on the crop sheet |
| Faces | No visible change of identity, eye shape, nose or jaw in any portrait set (judged side by side) |
| Skin | Pores still visible at 100% with Smooth skin at 40 |
| Speed (12 MP, GPU) | Denoise ≤ 15 s, 2x ≤ 45 s |
| Stability | No crash or out-of-memory over 20 saves in a row |

## Comparison harness

`tools/ai_compare.py` (Python 3, numpy, Pillow). For each photo make a folder with `original.jpg`,
`presetcam.jpg` and `samsung.jpg` (and `iphone.jpg` if available), then run:

```
python3 tools/ai_compare.py sets/ --out report/
```

It writes `report.md`/`report.csv` (colour shift, structure change, detail, noise, all relative to the
original) and one crop sheet per set showing the same 100% region from every version.

## What to shoot (12 sets)

1. Night portrait, one face, indoor light (denoise, skin, eyes)
2. Night street scene with signs and fine text (denoise, 2x)
3. Daylight portrait, close, natural light (skin, blemishes, redness, teeth)
4. Group of 3–4 people, medium distance (faces only mask, identity)
5. Back-lit portrait (face light)
6. Portrait with glasses (eyes, identity)
7. Hair against sky (edges, halos after 2x)
8. 3x telephoto, distant building (2x detail)
9. 10x telephoto, text on a sign (2x detail, no invented letters)
10. Fabric or brick close-up (repeated textures after 2x)
11. Low-light food or table (denoise on smooth gradients)
12. Older or compressed photo from the gallery (denoise, 2x)

For each: shoot with PresetCam, edit in PresetCam's editor and in Samsung Gallery with the matching
Galaxy AI tool at similar strength, and export all three.

## Not in A1

AI B (4x, deblur, compression repair, makeup, hair, body, masks and brush, healing, layers,
background tools, object removal) and the published models (A2).

## Model review (1.16.3)

Each on-device model was checked against newer options that run on a phone and allow commercial use:

- **Denoise, NAFNet SIDD (MIT):** kept. It was trained on real smartphone noise and runs on the GPU in FP16. SCUNet and Restormer are heavier for no visible gain on phone photos.
- **Upscale, Real-ESRGAN x2plus and x4plus (BSD-3):** kept. SwinIR and HAT score higher on benchmarks but use attention layers the LiteRT GPU delegate can't run, so they would fall back to the CPU and take minutes per photo. realesr-general-x4v3 is faster but softer.
- **Eraser, MI-GAN 512 (MIT):** kept. LaMa fills large areas a little better but its FFT layers don't run on the LiteRT GPU delegate.
- **Masks, MediaPipe Selfie Multiclass and Hair (Apache-2.0):** kept. RMBG, SegFormer and EdgeSAM are excluded for licence reasons; Depth Anything V2 Base/Large are non-commercial.
- **Faces, ML Kit face detection and contours:** kept; face checks now run on a 6000 px copy, so 200 MP photos work.
- **Runtime:** GPU delegate in FP16 with sustained-speed kernels and a compiled-kernel cache (unchanged). The CPU fallback now uses XNNPACK on up to 6 cores instead of 4.
- **NPU:** not used yet. Qualcomm's QNN delegate needs per-chip model builds; it's a separate piece of work.
- **Smart retouch** (new) picks the tools itself: AI denoise when noise is visible and the model is downloaded and fits in memory, the develop sliders otherwise, and the portrait Retouch at a gentle 50 when there are faces.

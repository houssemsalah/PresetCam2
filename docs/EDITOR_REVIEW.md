# Photo editor review (0.12.0)

A tool-by-tool review of the editor against Lightroom Mobile, Samsung Gallery's editor and
BeautyPlus, and what 0.12.0 changed.

## Access and look

| Issue in 0.11.0 | 0.12.0 |
|---|---|
| Editor reachable only from Settings | Tap the camera's gallery thumbnail; "Edit in PresetCam" from Gallery's share and edit menus; launcher shortcut "Edit a photo" |
| Light pink theme unlike the camera | Camera's black, graphite and yellow palette; light status bar icons |
| Five tabs did not fit narrow screens | Tabs share the width equally |
| Tool labels clipped | Labels ellipsize; applied tools are marked in yellow |
| Messages hard to read | White text on a bordered graphite card |

## Engine

0.11.0 applied gamma-space curves with fixed pixel radii, so the preview, the zoomed view and
the saved photo looked different, and strong settings clipped colours and haloed edges.

0.12.0 replaces it:

- **Tone** works in linear light with a soft highlight shoulder that keeps hue, like Lightroom's
  process version. Exposure is in stops.
- **Highlights, Shadows, Clarity** use a guided filter on log luminance, which recovers skies and
  opens shadows without the halos of a blur-based local contrast.
- **Temperature and Tint** use Bradford chromatic adaptation along the Planckian locus, so warming
  behaves like changing the light, not like a colour overlay.
- **Saturation and Vibrance** scale chroma in OKLab and search back into gamut, so strong colour
  never clips to flat patches. Vibrance protects skin tones.
- **Dehaze** uses the dark-channel prior with guided refinement.
- **Sharpen** is band-limited with a halo clamp. **Noise** and **Colour noise** are guided filters
  that keep edges.
- **Vignette and Grain** are computed in photo coordinates, so a crop or a zoomed view matches.
- Every radius is a fraction of the photo's long side: preview, 100 % zoom and the save agree.

## Tool by tool

| Tool | Lightroom / Samsung equivalent | Status |
|---|---|---|
| Exposure, Brightness, Contrast | Light panel | Rebuilt |
| Highlights, Shadows, Whites, Blacks | Light panel | Rebuilt; Whites and Blacks new |
| Temperature, Tint | White balance | Rebuilt |
| Vibrance, Saturation | Colour panel | Rebuilt; Vibrance new |
| Texture, Clarity, Dehaze | Effects panel | New |
| Sharpen, Noise, Colour noise | Detail panel | Rebuilt; Colour noise new |
| Vignette, Grain | Effects panel | New |
| Portrait retouch and reshape | BeautyPlus | Unchanged engine; restyled |
| AI denoise, AI 2x detail | Lightroom Denoise / Super Resolution | Models now published |

## Not yet there

- Crop and rotate, HSL per-colour mixer, curves, masks by subject or sky, and Looks inside the
  editor. Subject and sky masks need the AI B models.
- AI B (object eraser, portrait blur with movable focus, remove background, sky fix, auto enhance)
  is the next round. Generative fill needs a cloud model and is not offered.

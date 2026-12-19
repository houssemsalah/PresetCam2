# Does the saved photo look like the preview and the 100 % zoom?

Done the way the 0.13 editor does it: the guides come from the 2048 px preview, the preview is developed on the GPU, the save is developed at full size in 1024 px tiles, the zoom patch is a 100 % region. Mean RGB difference 0..255; above 2.0 reads as a visible mismatch. GPU vs CPU compares the same preview on both engines.

Engines: preview CPU (GPU result differs from the reference (70.93% off, worst 166) on Android Emulator OpenGL ES Translator (Google SwiftShader) / OpenGL ES 3.0 (OpenGL ES 3.0 SwiftShader 4.0.0.1)), reference not started.

- Exposure +3.50: preview 1.15, zoom 0.00, GPU vs CPU 0.00 (ok)
- Contrast +70: preview 0.46, zoom 0.00, GPU vs CPU 0.00 (ok)
- Highlights +70: preview 0.16, zoom 0.00, GPU vs CPU 0.00 (ok)
- Shadows +70: preview 0.52, zoom 0.00, GPU vs CPU 0.00 (ok)
- Whites +70: preview 0.10, zoom 0.00, GPU vs CPU 0.00 (ok)
- Blacks +70: preview 0.47, zoom 0.00, GPU vs CPU 0.00 (ok)
- Temp +70: preview 0.27, zoom 0.00, GPU vs CPU 0.00 (ok)
- Tint +70: preview 0.31, zoom 0.00, GPU vs CPU 0.00 (ok)
- Vibrance +70: preview 0.40, zoom 0.00, GPU vs CPU 0.00 (ok)
- Saturation +70: preview 0.49, zoom 0.00, GPU vs CPU 0.00 (ok)
- Texture +70: preview 0.75, zoom 0.00, GPU vs CPU 0.00 (ok)
- Clarity +70: preview 0.13, zoom 0.00, GPU vs CPU 0.00 (ok)
- Dehaze +70: preview 0.51, zoom 0.00, GPU vs CPU 0.00 (ok)
- Vignette +70: preview 0.30, zoom 0.00, GPU vs CPU 0.00 (ok)
- Grain 70: preview 1.11, zoom 0.00, GPU vs CPU 0.00 (ok)
- Sharpening 105: preview 0.72, zoom 0.00, GPU vs CPU 0.00 (ok)
- Noise reduction 70: preview 0.52, zoom 0.00, GPU vs CPU 0.00 (ok)
- Colour noise 70: preview 0.29, zoom 0.00, GPU vs CPU 0.00 (ok)
- Everyday edit: preview 1.07, zoom 0.00, GPU vs CPU 0.00 (ok)

19 of 19 edits match.
- Portrait Smooth + Face light + Slim (older engine): preview 0.02 (ok)

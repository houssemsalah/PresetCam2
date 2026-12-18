# AI models: download from the published list and run on a noisy crop

- Model list: Ready
- Real-ESRGAN general 2x: 4 MB downloaded and checked in 0 s
- SCUNet real-photo denoise: 77 MB downloaded and checked in 5 s
- AI denoise: applied false (The model failed on this phone: Internal error: Cannot create interpreter: Didn't find op for builtin opcode 'PAD' version '5'. An older version of this builtin might be supported. Are you using an old TFLite binary with a newer model?

Registration failed.
), 0.0 s on the emulator's CPU, error against the clean photo 11.55 -> 11.55 (FAIL no better than the noisy input)
- AI 2x detail: applied true, 19.6 s on the emulator's CPU, output 1024x1024 from 512x512

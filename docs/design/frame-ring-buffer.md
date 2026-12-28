# Frame ring buffer (planned, after the 1.23.26 review)

## Measured problem
Smart photo, 4 frames: frames in 2.4-2.9 s, merge 1.4-1.8 s, save about 0.5 s (Dec 25 log). RAW
frames arrive about 0.6 s apart. The requests are already queued at once, but each still goes
through CameraX ImageCapture's full JPEG path one at a time. The thumbnail already shows the first
frame at once and the merge runs in the background, so the cost is the time until the next shot
can merge and until the photo is in the gallery.

## Plan
Keep the last N full-resolution YUV frames in a ring (Camera2 interop, ImageReader, budgeted by
memory class); at the shutter take the frames around the press from the ring, so 4 frames cost no
extra sensor time and the press is zero-lag. Merge from YUV, encode once.

## Checks before it ships
Measured on the S25 Ultra: frames time under 300 ms for 4 frames, no preview stutter, memory within
the budget in QUALITY_STANDARD.md, and the same merge quality (golden photos, side by side).

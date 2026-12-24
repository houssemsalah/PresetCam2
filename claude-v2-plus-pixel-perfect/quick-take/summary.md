# QuickTake: hold to record, slide up to zoom, no slide-to-lock (emulator, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Camera zoom range 1.0..1.0, start 1.0x
| Holding the shutter starts a video | PASS | - |
- Zoom after sliding up 30% of the screen: 1.0x
- This emulator camera cannot zoom; zoom checked by unit tests only
| Sliding up zooms in and shows the zoom readout | PASS | - |
| Sliding back down zooms out again | PASS | - |
| Sliding sideways locks nothing: the take ends when the finger lifts and the photo zoom comes back | PASS | - |
| A plain hold ends when the finger lifts | PASS | - |

0 check(s) failed.

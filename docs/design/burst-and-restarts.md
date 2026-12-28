# Burst frames lost on a camera restart; restarts that cost time

Version 1.23.26. Dec 25 review items 4 and 6.

## Measured problem
- Three bursts failed with "Burst frame failed (code 3) Camera is closed" (20:21:29, 20:31:38,
  20:31:55). The stack in diagnostics.txt runs CameraViewModel.runSessionOnShow -> apply -> bind ->
  unbindAll while burst requests were still queued. The photo was lost.
- 56 rebinds logged as "settings changed" with no word on which setting; 86 open/close cycles;
  extension and slow-motion support were re-read 50 times (each extension query loads vendor code).

## Fix
- CameraEngine counts frames asked for and not yet answered (JPEG and RAW+JPEG, counted once per
  frame whether it succeeds or fails). bind() waits for them, at most 4 s (a 12-frame Night burst
  at 1/4 s is about 3 s), before unbindAll, and logs how long it waited.
- The rebind line names the changed fields (lens, aspect, gpuFilter, mergeFrames, ...).
- Extension availability is cached per camera id and facing; slow-motion rates per camera id.

## Not done yet, on purpose
Taking processing-only settings out of the bind needs to know which fields change in real use.
The next phone run's log now says so; the change is planned from that, not guessed.

## Proof
Compiles in CI. The phone run is the check: no "Camera is closed" burst failures, and a
"Rebind waited" line where one would have happened.

## 1.23.27: the wait that stuck (second review, should-fix 2)
The count of frames in flight was only lowered by frame callbacks. When unbindAll dropped queued
requests, their callbacks never came, the count stayed above zero and every later bind waited the
full 4 s. The count now lives in InFlightFrames; every unbind goes through one function that resets it, as does a
wait that times out, and a late answer from a frame asked before the reset no longer counts. InFlightFramesTest covers answered frames, a frame never answered and a late answer after a reset. Still to prove
on the phone: no "Camera is closed" burst failure and no 4 s waits in a row.

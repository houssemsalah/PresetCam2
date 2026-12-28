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

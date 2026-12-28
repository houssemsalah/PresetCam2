# AI models close when unused

Version 1.23.26. Dec 25 review: native memory grew from 272 to 805 MB over the run.

## Measured problem
Per case (run.json, memory_native_change_mb): the four AI cases added 226 MB, Beauty's first shot
132 MB (one-time face models). The 52 preset shots held steady near 620 MB, so the capture path
does not leak. PhotoEditor kept every opened model until the editor closed; the self-test's editor
lives for the whole run.

## Fix
After each model run, a check is scheduled on the AI thread; if no model has run for 90 s, every
open model is closed. All model work is on that one thread, so a close never meets a running model.
The compiled GPU program cache keeps the next open quick.

## Proof
Compiles in CI. Phone run: the "AI models closed after 90 s unused" line after the AI cases, and
native memory back down for the cases after them.

## 1.23.27: counted from the end of a run (second review, should-fix 4)
1.23.26 stamped the time when a model run started and queued a new check after each run, so a
run longer than 90 s could be closed under itself on the next check, and checks piled up.
IdleClose now marks a run's start and end; the 90 s count starts at the end, a check during a run
does nothing, and only one check is ever pending (it reschedules itself for the time left). The
executor drops delayed checks on shutdown. IdleCloseTest covers the 90 s counted from the last end, a run longer than 90 s and
a check during a run. The memory figures above explain about 358 MB of the 533 MB growth;
the rest is still to be traced on the phone run.

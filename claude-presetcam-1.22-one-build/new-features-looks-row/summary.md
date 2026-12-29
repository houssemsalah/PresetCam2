# Camera looks row grouped by feel (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Group headings seen: Vivid, Warm, Soft, Cinematic, Pro
- Thumbnail nodes read: 5, stale on reading: 3 (R-078)
- Over 12 reads: 60 thumbnail nodes found, 36 could not be read (R-078)
- Tapping the 'Toned mono' thumbnail chose it; its name shows above it
| Looks row shows group headings | FAIL | IllegalStateException: the Controls sheet did not open |

1 check(s) failed.
- Looks row shows group headings: IllegalStateException: the Controls sheet did not open

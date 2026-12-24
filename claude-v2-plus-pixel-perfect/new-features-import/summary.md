# Shared .cube and .xmp open the import screen and are kept (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Inserted content://media/external/downloads/20, content://media/external/downloads/21
| Write a .cube and an .xmp into Downloads | PASS | - |
- Phase REVIEW, rows: UiTest Cube 197568 (CUBE, NEW), UiTest Punchy 197568 (LIGHTROOM, NEW), failures: 
| SEND_MULTIPLE opens the import screen with both styles | PASS | - |
- Summary '2 kept'; repository has 2 styles; cube CUBE/lut-59aab5e1-c817-478d-8d4a-3c68959cd4fc.bin, xmp LIGHTROOM
| Keep all saves both into StyleRepository | PASS | - |

0 check(s) failed.

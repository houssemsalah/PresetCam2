# Shared .cube and .xmp open the import screen and are kept (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Inserted content://media/external/downloads/20, content://media/external/downloads/21
| Write a .cube and an .xmp into Downloads | PASS | - |
- Phase REVIEW, rows: UiTest Cube 46221 (CUBE, NEW), UiTest Punchy 46221 (LIGHTROOM, NEW), failures: 
| SEND_MULTIPLE opens the import screen with both styles | PASS | - |
- Summary '2 kept'; repository has 2 styles; cube CUBE/lut-686852bd-9cac-44c1-bd9b-e78d76b79d78.bin, xmp LIGHTROOM
| Keep all saves both into StyleRepository | PASS | - |

0 check(s) failed.

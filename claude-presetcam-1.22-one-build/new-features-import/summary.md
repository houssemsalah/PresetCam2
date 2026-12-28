# Shared .cube and .xmp open the import screen and are kept (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Inserted content://media/external/downloads/20, content://media/external/downloads/21
| Write a .cube and an .xmp into Downloads | PASS | - |
- Phase REVIEW, rows: UiTest Cube 959164 (CUBE, NEW), UiTest Punchy 959164 (LIGHTROOM, NEW), failures: 
| SEND_MULTIPLE opens the import screen with both styles | PASS | - |
- Summary '2 kept'; repository has 2 styles; cube CUBE/lut-f68ed794-b35b-45cb-bcf6-6abdb3a206b2.bin, xmp LIGHTROOM
| Keep all saves both into StyleRepository | PASS | - |

0 check(s) failed.

# Editor crop 1:1, Apply, Save a square copy (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- Photo: content://media/external/images/media/23
| Take a photo | PASS | - |
| Edit opens the editor on the photo | PASS | - |
- Geometry: aspect SQUARE, crop CropRect(left=-1.04165565E-10, top=0.125, right=1.0, bottom=0.875), on a 960×1280 preview → ratio 1.00
| Crop tab, 1:1, Apply sets a square crop | PASS | - |
- Saved copy content://media/external/images/media/24: 960×960
| Save writes a square copy | PASS | - |

0 check(s) failed.

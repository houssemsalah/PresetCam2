# Device tests (Galaxy S25 Ultra over USB)

Scripts that drive the debug app with adb and uiautomator and record results in `docs/test-cases.csv`
through `tools/testcases/Set-Result.ps1`. Needs `adb` at `%LOCALAPPDATA%\Android\platform-tools`.

| Script | Does |
|---|---|
| `ui.ps1` | Tap a screen element by text (`-Tap`, `-Exact`) or list the screen (`-Find`) |
| `ci.ps1 -Sha <sha> [-Wait]` | Report the CI run for a commit and its failure annotations (uses the stored git login) |
| `batch1.ps1 -Build <sha>` | Super-resolution and normal Smart timing, read-back XMP, error scan |
| `batch2.ps1 -Build <sha>` | RAW from each lens, Tripod night RAW with kept bursts, kill mid-capture, 15 photos in a row |
| `batch3.ps1 -Build <sha> [-From n -To n]` | All 51 presets: select, shoot or record 6 s, check the file |

Install the CI build without a browser: the phone downloads it itself
(`adb shell curl -L -o /sdcard/Download/pc.apk <release url>`), then
`adb shell "cp /sdcard/Download/pc.apk /data/local/tmp/ && pm install -r /data/local/tmp/pc.apk"`.
The mode strip scrolls, so scripts swipe it until `PHOTO` or `VIDEO` shows.

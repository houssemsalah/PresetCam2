# C15/ST27/E09 location tags (emulator, Android 17, API 37)

- Mocked gps, network, fused at 36.8065, 10.1815
- ok: Mock location provider
- No system dialog (permission yes already)
- Location tags on; fine location yes, coarse yes
- ok: Location tags switch asks for permission and turns on
- with-location: saved 221 KB in 5146 ms
- Photo GPS: 36.8065, 10.1815
- ok: Photo carries the location (C15)
- Edited copy GPS: 36.8065, 10.1815
- ok: Edited copy keeps the location (E09)
- without-location: saved 222 KB in 5907 ms
- Photo with tags off: GPS none
- ok: Off: photos carry no location (ST27)
- ok: No crash in the log

0 check(s) failed.

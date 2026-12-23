# Preset browser: search, group tab, choosing, front camera (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- 'raw': 7 expected (builtin.daylight_raw, builtin.tripod_night_raw, builtin.golden_hour, builtin.landscape, builtin.architecture, builtin.concert…), on screen: builtin.daylight_raw, builtin.tripod_night_raw, builtin.golden_hour, builtin.landscape, builtin.architecture, builtin.concert, builtin.vlog_walk
| Search 'raw' shows only matching presets | PASS | - |
| A group tab lists only that group's presets | FAIL | IllegalStateException: no 'Night' tab in the browser |
- Chose Tripod night RAW (Night, not a favourite) from Daily (Everyday)
| A non-favourite preset from another group is chosen from the browser | PASS | - |
- Selfie natural: facing FRONT
| A front-camera preset chosen in the browser switches to the front camera | PASS | - |

1 check(s) failed.
- A group tab lists only that group's presets: IllegalStateException: no 'Night' tab in the browser

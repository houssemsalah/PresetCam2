# Preset browser: search, group tab, choosing, front camera (emulator, Android 17, API 37)

| Check | Verdict | Detail |
|---|---|---|
- 'raw': 7 expected (builtin.daylight_raw, builtin.tripod_night_raw, builtin.golden_hour, builtin.landscape, builtin.architecture, builtin.concert…), on screen: builtin.daylight_raw, builtin.tripod_night_raw, builtin.golden_hour, builtin.landscape, builtin.architecture, builtin.concert, builtin.vlog_walk
| Search 'raw' shows only matching presets | PASS | - |
- Tab Night: builtin.night, builtin.tripod_night_raw, builtin.concert, builtin.night_city, builtin.selfie_night, builtin.cinematic_night, builtin.moon, builtin.night_stack
| A group tab lists only that group's presets | PASS | - |
- Chose Tripod night RAW (Night, not a favourite) from Daily (Everyday)
| A non-favourite preset from another group is chosen from the browser | PASS | - |
- Selfie natural: facing FRONT
| A front-camera preset chosen in the browser switches to the front camera | PASS | - |

0 check(s) failed.

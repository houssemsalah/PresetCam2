# K04 backup and restore (emulator, Android 17, API 37)

- Backup: 2399 bytes, 1 presets, 1 edits
- ok: Back up changed settings and a new preset
- Restore: 'Restored 1 preset, camera settings, pro video settings, battery care and 1 photo edit', refused 0
- Settings and the test preset are back
- ok: Wipe, then restore brings everything back
- Undo: 'Back to how it was before the restore'
- ok: Undo the restore puts the wiped state back
- Damaged file refused: 'Not a PresetCam backup'
- ok: A damaged backup is refused and changes nothing

0 check(s) failed.

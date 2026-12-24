# S03 first launch and permissions (emulator, Android 17, API 37)

- At start: camera permission yes, microphone yes, location yes
- NOT RUN: the camera permission was already granted at install (adb install -g), and revoking it would kill the test process. Run this method after `pm revoke com.presetcam.debug android.permission.CAMERA` and `... RECORD_AUDIO`, without -g.

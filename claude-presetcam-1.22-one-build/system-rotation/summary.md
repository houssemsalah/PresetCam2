# R02 rotation, lock screen and split screen (emulator, Android 17, API 37)

- ok: Camera opens
- Turned left: display rotation 0, shutter on screen yes
- ok: Camera turned left
- Turned right: display rotation 0, shutter on screen yes
- ok: Camera turned right
- Turned natural: display rotation 0, shutter on screen yes
- ok: Camera turned natural
- turned-left: saved 219 KB in 10113 ms
- Turned-left photo: 960x1280, EXIF orientation 1 (a landscape photo is expected: either landscape pixels or a 90/270 orientation tag)
- ok: Photo taken with the phone turned left
- ok: Editor survives turning
- ok: Lock screen and back
- Multi-window request: 'Starting: Intent { cmp=com.presetcam.debug/com.presetcam.MainActivity }'. In multi-window: yes. Activity records: * Task{ec14380 #8 type=standard A=10237:com.presetcam.debug U=0 visible=true visibleRequested=true mode=multi-window translucent=false sz=1} / topResumedActivity=ActivityRecord{254658563 u0 com.presetcam.debug/com.presetcam.MainActivity t8} / * Hist  #0: ActivityRecord{254658563 u0 com.presetcam.debug/com.presetcam.MainActivity t8} / packageName=com.presetcam.debug processName=com.presetcam.debug / launchedFromUid=10237 launchedFromPackage=com.presetcam.debug launchedFromFeature=null userId=0 / app=ProcessRecord{cb13952 3426:com.presetcam.debug/u0a237}
- ok: Split screen (multi-window)
- ok: No crash in the log

0 check(s) failed.

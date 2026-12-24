# R03 low storage (emulator, Android 17, API 37)

- Free at start: 4556 MB; the app calls storage low below 500 MB
- ok: Fill the phone to 300 MB free
- App reads 300 MB free, about 60 photos, low=true
- Tag on screen: '0.3 GB free · about 60 photos'
- ok: Viewfinder shows low storage
- at-300mb: saved 220 KB in 5838 ms
- ok: A photo still saves whole at 300 MB free
- Nearly full: free 19 MB, new photo yes, message 'none'
- ok: Nearly full (about 20 MB free): capture saves whole or fails cleanly
- Entries since the test started that are empty or pending: none
- ok: No empty or pending gallery entries
- ok: No crash in the log
- Free after cleaning up: 4555 MB
- ok: warning gone after freeing space

0 check(s) failed.
